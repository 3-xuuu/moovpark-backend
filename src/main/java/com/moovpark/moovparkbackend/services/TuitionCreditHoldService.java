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
        Map<Integer,BigDecimal> unavailable=new HashMap<>();
        for(var e:ledger) if(e.getAmount().signum()<0) unavailable.merge(e.getCreditEntryId(),e.getAmount().negate(),BigDecimal::add);
        // Spend and hold overlap on the same issuance: merge, never overwrite.
        activeHeldByCreditEntry(root,student.getId(),intent.getCurrencyCode())
                .forEach((entryId,held) -> unavailable.merge(entryId,held,BigDecimal::add));
        BigDecimal left=amount;
        List<Portion> portions=new ArrayList<>();
        for(var entry:ledger) {
            if(entry.getAmount().signum()<=0 || !intent.getCurrencyCode().equals(entry.getCurrencyCode())) continue;
            BigDecimal available=entry.getAmount().subtract(unavailable.getOrDefault(entry.getId(),BigDecimal.ZERO));
            BigDecimal take=left.min(available.max(BigDecimal.ZERO));
            if(take.signum()>0) portions.add(new Portion(entry.getId(),take));
            left=left.subtract(take);
            if(left.signum()==0) break;
        }
        if(left.signum()!=0) throw new BusinessException("TUITION_CREDIT_INSUFFICIENT","There is not enough unheld tuition credit.");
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
        if(!hold.expiresAt().isAfter(LocalDateTime.now())) {
            release(intent.getId());
            return null;
        }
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
     * Releases expired ACTIVE holds in one statement. An expired hold no longer reserves credit (see
     * {@link #activeHeldByCreditEntry}), so this only stops the row from lingering as ACTIVE.
     * {@code SKIP LOCKED} keeps a row that a webhook is consuming right now out of the sweep.
     */
    @Transactional
    public int releaseExpired(int limit) {
        return jdbc.update("UPDATE tuition_credit_holds SET status='RELEASED',settled_at=CURRENT_TIMESTAMP "
                + "WHERE intent_id IN (SELECT intent_id FROM tuition_credit_holds WHERE status='ACTIVE' "
                + "AND expires_at<=CURRENT_TIMESTAMP ORDER BY expires_at LIMIT ? FOR UPDATE SKIP LOCKED)",limit);
    }

    /**
     * Amount still reserved per issuance for one student. Expired holds count as free: the cleanup job
     * releases them later, and a stale row must not block a real payment in the meantime.
     */
    @Transactional(readOnly=true)
    public Map<Integer,BigDecimal> activeHeldByCreditEntry(Integer rootTenantId,Integer studentId,String currencyCode) {
        Map<Integer,BigDecimal> held=new HashMap<>();
        jdbc.query("SELECT p.credit_entry_id,SUM(p.amount) AS held FROM tuition_credit_hold_parts p "
                        +"JOIN tuition_credit_holds h ON h.intent_id=p.intent_id "
                        +"JOIN tuition_credit_ledger c ON c.id=p.credit_entry_id "
                        +"WHERE h.status='ACTIVE' AND h.expires_at>CURRENT_TIMESTAMP AND h.root_tenant_id=? "
                        +"AND h.student_id=? AND h.currency_code=? GROUP BY p.credit_entry_id",
                rs -> {held.merge(rs.getInt(1),rs.getBigDecimal(2),BigDecimal::add);},rootTenantId,studentId,currencyCode);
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
