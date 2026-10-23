package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

class SessionEarnedRevenueIT extends RoleAuditTestSupport {
    final ObjectMapper json=new ObjectMapper();
    @Autowired SessionLedgerRepository ledger;
    @Autowired MoovPassKeyRepository keys;
    private MvcResult report(User user,Integer classId,String from,String to) throws Exception {
        return mockMvc.perform(get("/api/partner/revenue/classes/"+classId+"/earned")
                .param("from",from).param("to",to).header("Authorization",bearer(user))).andReturn();
    }
    private SessionLedgerEntry row(Student student,ClassEntity clazz,MoovPassKey key,LedgerEntryType kind,int quantity,
                                   String amount,String currency,int month,int day) {
        return ledger.save(SessionLedgerEntry.builder().studentId(student.getId()).classId(clazz.getId()).moovPassKeyId(key.getId())
                .entryType(kind).quantity(quantity).lotAmount(amount==null?null:new BigDecimal(amount)).lotCurrency(currency)
                .createdAt(LocalDateTime.of(2026,month,day,12,0)).build());
    }
    private MoovPassKey card(Student child,ClassEntity clazz,Partner root) {
        return keys.save(MoovPassKey.builder().studentId(child.getId()).classId(clazz.getId()).partnerId(root.getId())
                .passType(3).passCategory(2).totalSessions(20).remainingSessions(14).durationDays(0)
                .keyCode("earned-"+uid()).generatedAt(LocalDateTime.now()).build());
    }
    @Test void financeReportPricesHistoricalClosedClassAndRevokedPassThroughHttp() throws Exception {
        var root=rootCenter("Earned "+uid());var owner=ownerUserOf(root);var clazz=classOf(root);
        var parent=parentOf(root);var child=studentOf(root,parentRepository.findByUserId(parent.getId()).orElseThrow().getId());
        var key=card(child,clazz,root);
        row(child,clazz,key,LedgerEntryType.PURCHASE,10,"1000000","VND",8,1);
        row(child,clazz,key,LedgerEntryType.PURCHASE,10,"3000000","VND",8,2);
        row(child,clazz,key,LedgerEntryType.CONSUME,-6,null,null,9,1);
        row(child,clazz,key,LedgerEntryType.CONSUME_REVERSAL,6,null,null,10,1);
        key.revoke("WITHDRAWN");keys.save(key);clazz.close();classRepository.save(clazz);
        var response=report(owner,clazz.getId(),"2026-09-01","2026-09-30");
        assertThat(response.getResponse().getStatus()).as(body(response)).isEqualTo(200);
        var result=json.readTree(body(response));assertThat(result.get("classId").asInt()).isEqualTo(clazz.getId());
        assertThat(result.get("from").asText()).isEqualTo("2026-09-01");assertThat(result.get("to").asText()).isEqualTo("2026-09-30");
        assertThat(result.get("basis").asText()).isEqualTo("POSTED_SESSION_VALUE");
        assertThat(result.get("amounts").size()).isEqualTo(1);assertThat(result.get("amounts").get(0).get("currencyCode").asText()).isEqualTo("VND");
        assertThat(result.get("amounts").get(0).get("amount").decimalValue()).isEqualByComparingTo("600000");
        assertThat(result.get("chargedSessionChange").asInt()).isEqualTo(6);assertThat(result.get("freeSessionChange").asInt()).isZero();
        assertThat(result.get("unresolvedSessionsAtStart").asInt()).isZero();assertThat(result.get("unresolvedSessionsAtEnd").asInt()).isZero();
        assertThat(result.get("complete").asBoolean()).isTrue();
        assertThat(report(staffOf(root,StaffRole.ACCOUNTANT),clazz.getId(),"2026-09-01","2026-09-30").getResponse().getStatus()).isEqualTo(200);
        assertThat(ledger.findByStudentIdAndClassIdOrderByCreatedAtAscIdAsc(child.getId(),clazz.getId())).hasSize(4);
        var correction=report(owner,clazz.getId(),"2026-10-01","2026-10-01");
        assertThat(correction.getResponse().getStatus()).as(body(correction)).isEqualTo(200);
        assertThat(json.readTree(body(correction)).get("amounts").get(0).get("amount").decimalValue()).isEqualByComparingTo("-600000");
    }
    @Test void reportRejectsOtherTenantsBranchesAndNonFinanceRoles() throws Exception {
        var root=rootCenter("EarnedScope "+uid());var a=branchOf(root,"a"+uid());var b=branchOf(root,"b"+uid());
        var clazz=classOf(a);
        for (var user:List.of(ownerUserOf(rootCenter("OtherEarned "+uid())),ownerUserOf(b),parentOf(root),teacherOf(root),
                staffOf(root,StaffRole.RECEPTION),staffOf(root,StaffRole.SALES),staffOf(root,StaffRole.ACADEMIC)))
            assertThat(report(user,clazz.getId(),"2026-09-01","2026-09-30").getResponse().getStatus()).isEqualTo(403);
        assertThat(report(ownerUserOf(a),clazz.getId(),"2026-09-01","2026-09-30").getResponse().getStatus()).isEqualTo(200);
        assertThat(report(ownerUserOf(root),clazz.getId(),"2026-09-01","2026-09-30").getResponse().getStatus()).isEqualTo(200);
    }
    @Test void invalidDatesRejectAndUnpricedSessionsStayExplicit() throws Exception {
        var root=rootCenter("EarnedUnknown "+uid());var owner=ownerUserOf(root);var clazz=classOf(root);
        var parent=parentOf(root);var child=studentOf(root,parentRepository.findByUserId(parent.getId()).orElseThrow().getId());
        var key=card(child,clazz,root);row(child,clazz,key,LedgerEntryType.CONSUME,-1,null,null,9,1);
        var response=report(owner,clazz.getId(),"2026-09-01","2026-09-30");
        assertThat(response.getResponse().getStatus()).as(body(response)).isEqualTo(200);
        var result=json.readTree(body(response));assertThat(result.get("amounts").size()).isZero();
        assertThat(result.get("unresolvedSessionsAtEnd").asInt()).isEqualTo(1);assertThat(result.get("complete").asBoolean()).isFalse();
        var invalid=report(owner,clazz.getId(),"2026-09-30","2026-09-01");
        assertThat(invalid.getResponse().getStatus()).isEqualTo(400);assertThat(body(invalid)).contains("REVENUE_DATE_RANGE_INVALID");
        assertThat(report(owner,clazz.getId(),"bad-date","2026-09-01").getResponse().getStatus()).isEqualTo(400);
    }
}
