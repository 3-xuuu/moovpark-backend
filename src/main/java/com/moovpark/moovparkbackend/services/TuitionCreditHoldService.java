package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.TuitionCreditEntry;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.repositories.TuitionCreditAccountRepository;
import com.moovpark.moovparkbackend.repositories.TuitionCreditEntryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** Reserves issuance-level tuition credit without changing the append-only ledger. */
@Service
@RequiredArgsConstructor
public class TuitionCreditHoldService {
    private final TuitionCreditAccountRepository accounts;
    private final TuitionCreditEntryRepository credits;
    private final JdbcTemplate jdbc;

    public record Portion(Integer creditEntryId,BigDecimal amount) {}
    public record Hold(Long intentId,Integer chargeId,Integer rootTenantId,Integer studentId,String currencyCode,
                       BigDecimal amount,String requestHash,String status,LocalDateTime expiresAt,Integer actorUserId,
                       List<Portion> portions) {}

    @Transactional
    public Hold reserve(TuitionPaymentIntent intent, TuitionCharge charge, Student student, BigDecimal amount,
                        String requestHash,Integer actorUserId) {
        Hold old=current(intent.getId());
        if(old!=null) {
            if(old.requestHash().equals(requestHash)) return old;
            throw new BusinessException("TUITION_ONLINE_CREDIT_HOLD_MISMATCH","A different credit hold already exists.");
        }
        Integer root=student.getRootTenantId();
        if(root==null || actorUserId==null || intent.getExpiresAt()==null || amount==null || amount.signum()<=0
                || !Objects.equals(charge.getStudentId(),student.getId())
                || !Objects.equals(charge.getCurrencyCode(),intent.getCurrencyCode())
                || amount.compareTo(charge.getTotalAmount())>=0)
            throw new BusinessException("TUITION_ONLINE_CREDIT_AMOUNT","Use valid credit smaller than the charge total.");
        accounts.ensureAccount(student.getId(),root);
        var account=accounts.lockAccount(student.getId()).orElseThrow();
        if(!Objects.equals(account.getRootTenantId(),root)) throw new BusinessException("Tuition credit tenant mismatch.");
        List<TuitionCreditEntry> ledger=credits.findByRootTenantIdAndStudentIdOrderByIdAsc(root,student.getId());
        // Only active holds are passed here: allocate() already derives spent amounts from the negative
        // ledger rows. Adding them again would subtract every prior spend twice and reject a checkout
        // that has enough credit (P1-9).
        Map<Integer,BigDecimal> held=activeHeldByCreditEntry(root,student.getId(),intent.getCurrencyCode());
        // Same FIFO implementation as every other spend path. The previous hand-written loop drifted
        // from TuitionCreditService.allocate and could hold credit the counter then refused (P1-9).
        List<Portion> portions=TuitionCreditService.allocate(ledger,intent.getCurrencyCode(),amount,held)
                .stream().map(p -> new Portion(p.credit().getId(),p.amount())).toList();
        jdbc.update("INSERT INTO tuition_credit_holds(intent_id,charge_id,root_tenant_id,student_id,currency_code,amount,request_hash,status,expires_at,actor_user_id) "
                        +"VALUES (?,?,?,?,?,?,?,'ACTIVE',?,?)",intent.getId(),charge.getId(),root,student.getId(),
                intent.getCurrencyCode(),amount,requestHash,intent.getExpiresAt(),actorUserId);
        for(var part:portions) jdbc.update("INSERT INTO tuition_credit_hold_parts(intent_id,credit_entry_id,amount) VALUES (?,?,?)",
                intent.getId(),part.creditEntryId(),part.amount());
        return current(intent.getId());
    }

    @Transactional
    public Hold consume(TuitionPaymentIntent intent,TuitionCharge charge,Integer actorUserId) {
        Hold hold=lock(intent.getId());
        if(hold==null) return null;
        if("CONSUMED".equals(hold.status())) return hold;
        if(!"ACTIVE".equals(hold.status()) || !hold.chargeId().equals(charge.getId())
                || !hold.currencyCode().equals(charge.getCurrencyCode())) return null;
        // The intent TTL is a dedupe window, not the vendor link's real deadline. A late webhook
        // for an ACTIVE hold must still settle; otherwise the parent paid and the credit was released.
        accounts.lockAccount(hold.studentId()).orElseThrow();
        Map<Integer,TuitionCreditEntry> sources=credits.findByRootTenantIdAndStudentIdOrderByIdAsc(
                hold.rootTenantId(),hold.studentId()).stream().collect(Collectors.toMap(TuitionCreditEntry::getId,e -> e));
        for(var part:hold.portions()) {
            var source=sources.get(part.creditEntryId());
            if(source==null) throw new BusinessException("TUITION_CREDIT_INCONSISTENT","Held credit source is missing.");
            credits.save(TuitionCreditEntry.builder().rootTenantId(hold.rootTenantId()).studentId(hold.studentId())
                    .chargeId(charge.getId()).creditEntryId(source.getId()).sourceRevenueId(source.getSourceRevenueId())
                    .custodianNodeId(source.getCustodianNodeId()).currencyCode(hold.currencyCode())
                    .entryType("CHARGE_APPLICATION").amount(part.amount().negate()).actorUserId(actorUserId).build());
        }
        credits.flush();
        jdbc.update("UPDATE tuition_credit_holds SET status='CONSUMED',settled_at=CURRENT_TIMESTAMP WHERE intent_id=? AND status='ACTIVE'",intent.getId());
        return current(intent.getId());
    }

    @Transactional
    public boolean release(Long intentId) {
        return jdbc.update("UPDATE tuition_credit_holds SET status='RELEASED',settled_at=CURRENT_TIMESTAMP WHERE intent_id=? AND status='ACTIVE'",intentId)>0;
    }

    /**
     * Releases ACTIVE holds whose intent is already dead, plus stale PENDING intents older than the
     * vendor-link grace window. The 30-minute intent TTL is only a dedupe window, so a hold must not be
     * released while its link may still be paid; doing that loses the credit reservation on a late webhook.
     * {@code SKIP LOCKED} keeps a row that a webhook is consuming right now out of the sweep.
     */
    @Transactional
    public int releaseExpired(int limit) {
        return jdbc.update("UPDATE tuition_credit_holds SET status='RELEASED',settled_at=CURRENT_TIMESTAMP "
                + "WHERE intent_id IN (SELECT h.intent_id FROM tuition_credit_holds h "
                + "JOIN tuition_payment_intents i ON i.id=h.intent_id "
                + "WHERE h.status='ACTIVE' AND (i.status<>'PENDING' "
                + "OR i.expires_at<CURRENT_TIMESTAMP-INTERVAL '24 hours') "
                + "ORDER BY h.expires_at LIMIT ? FOR UPDATE OF h SKIP LOCKED)",limit);
    }

    /**
     * Amount still reserved per issuance for one student. Every ACTIVE hold reserves credit until it is
     * explicitly released or consumed, regardless of the intent's dedupe TTL.
     */
    @Transactional(readOnly=true)
    public Map<Integer,BigDecimal> activeHeldByCreditEntry(Integer rootTenantId,Integer studentId,String currencyCode) {
        return activeHeldByCreditEntry(rootTenantId,studentId,currencyCode,null);
    }

    /** Same as {@link #activeHeldByCreditEntry} but ignores a hold on the charge being settled now. */
    @Transactional(readOnly=true)
    public Map<Integer,BigDecimal> activeHeldByCreditEntryExcludingCharge(Integer rootTenantId,Integer studentId,
                                                                          String currencyCode,Integer chargeId) {
        return activeHeldByCreditEntry(rootTenantId,studentId,currencyCode,chargeId);
    }

    private Map<Integer,BigDecimal> activeHeldByCreditEntry(Integer rootTenantId,Integer studentId,String currencyCode,
                                                            Integer excludedChargeId) {
        Map<Integer,BigDecimal> held=new HashMap<>();
        jdbc.query("SELECT p.credit_entry_id,SUM(p.amount) AS held FROM tuition_credit_hold_parts p "
                        +"JOIN tuition_credit_holds h ON h.intent_id=p.intent_id "
                        +"JOIN tuition_credit_ledger c ON c.id=p.credit_entry_id "
                        +"WHERE h.status='ACTIVE' AND h.root_tenant_id=? AND h.student_id=? AND h.currency_code=? "
                        +(excludedChargeId==null?"":"AND h.charge_id<>? ")
                        +"GROUP BY p.credit_entry_id",
                rs -> {held.merge(rs.getInt(1),rs.getBigDecimal(2),BigDecimal::add);},
                excludedChargeId==null?new Object[]{rootTenantId,studentId,currencyCode}
                        :new Object[]{rootTenantId,studentId,currencyCode,excludedChargeId});
        return held;
    }

    @Transactional(readOnly=true)
    public Hold current(Long intentId) {return read(intentId,false);}
    private Hold lock(Long intentId) {return read(intentId,true);}
    private Hold read(Long intentId,boolean lock) {
        var rows=jdbc.query("SELECT intent_id,charge_id,root_tenant_id,student_id,currency_code,amount,request_hash,status,expires_at,actor_user_id "
                        +"FROM tuition_credit_holds WHERE intent_id=?"+(lock?" FOR UPDATE":""),(rs,n) -> new Object[]{rs.getLong(1),
                rs.getInt(2),rs.getInt(3),rs.getInt(4),rs.getString(5),rs.getBigDecimal(6),rs.getString(7),rs.getString(8),
                rs.getTimestamp(9).toLocalDateTime(),rs.getInt(10)},intentId);
        if(rows.isEmpty()) return null;
        Object[] row=rows.getFirst();
        List<Portion> portions=jdbc.query("SELECT credit_entry_id,amount FROM tuition_credit_hold_parts WHERE intent_id=? ORDER BY credit_entry_id",
                (rs,n) -> new Portion(rs.getInt(1),rs.getBigDecimal(2)),intentId);
        return new Hold((Long)row[0],(Integer)row[1],(Integer)row[2],(Integer)row[3],(String)row[4],(BigDecimal)row[5],
                (String)row[6],(String)row[7],(LocalDateTime)row[8],(Integer)row[9],portions);
    }
}
