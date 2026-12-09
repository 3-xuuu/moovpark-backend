package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.moovpark.moovparkbackend.exceptions.AiServiceException;
import com.moovpark.moovparkbackend.models.Faq;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TranslationReview;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.FaqRepository;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Dịch nội dung bằng AI theo yêu cầu, đi qua toàn bộ stack thật: JWT + SecurityConfig, migration V211 (Flyway), các bước ghi của job
 * (JPA validate với entity), luồng nền {@code translationExecutor}. Chỉ ai-service được thay bằng bản giả ({@link AiServiceClient}).
 */
class TranslationJobIT extends RoleAuditTestSupport {
    private static final ObjectMapper JSON = new ObjectMapper();

    @MockBean AiServiceClient aiServiceClient;
    @Autowired FaqRepository faqRepository;
    @Autowired ApplicationEventPublisher publisher;

    @BeforeEach
    void echoTranslator() {
        when(aiServiceClient.translateContent(any())).thenAnswer(inv -> echo(inv.getArgument(0)));
    }

    /** Giả ai-service: bản dịch = "[<đích>] <chữ nguồn>", đủ để nhận ra ô nào đã đi qua. */
    @SuppressWarnings("unchecked")
    private static JsonNode echo(Map<String, Object> body) {
        ObjectNode out = JSON.createObjectNode();
        ArrayNode translations = out.putArray("translations");
        for (Map<String, Object> t : (List<Map<String, Object>>) body.get("texts")) {
            translations.addObject().put("key", (String) t.get("key")).put("text", "[" + body.get("target_language") + "] " + t.get("text"));
        }
        out.putArray("skipped");
        out.putObject("meta").put("model", "mock");
        return out;
    }

    private Partner tenant(String name) {
        Partner root = rootCenter(name);
        root.setSourceLang("vi");
        root.setIntroduction("Xin chào " + uid());
        root.setTranslationLangs(List.of("en"));
        root = partnerRepository.save(root);
        faqRepository.save(Faq.builder().partnerId(root.getId()).question("Học phí bao nhiêu?").answer("<p>Liên hệ " + uid() + "</p>").build());
        return root;
    }

    private MvcResult getStatus(User caller, String scope) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.get("/api/translation-jobs/status").param("scope", scope)
                .header("Authorization", bearer(caller))).andReturn();
    }

    private JsonNode lang(User caller, String code) throws Exception {
        MvcResult r = getStatus(caller, "TENANT");
        assertThat(r.getResponse().getStatus()).as(body(r)).isEqualTo(200);
        for (JsonNode l : JSON.readTree(body(r)).get("languages")) if (code.equals(l.get("lang").asText())) return l;
        throw new AssertionError("language not in status: " + code);
    }

    private MvcResult startJob(User caller, String targetLang, String scope) throws Exception {
        String payload = "{\"targetLang\":\"" + targetLang + "\"" + (scope == null ? "" : ",\"scope\":\"" + scope + "\"") + "}";
        return mockMvc.perform(MockMvcRequestBuilders.post("/api/translation-jobs").contentType(MediaType.APPLICATION_JSON)
                .content(payload).header("Authorization", bearer(caller))).andReturn();
    }

    private int startOk(User caller, String targetLang) throws Exception {
        MvcResult r = startJob(caller, targetLang, null);
        assertThat(r.getResponse().getStatus()).as(body(r)).isEqualTo(202);
        return JSON.readTree(body(r)).get("id").asInt();
    }

    private JsonNode awaitFinished(User caller, int jobId) throws Exception {
        JsonNode[] last = new JsonNode[1];
        await(() -> {
            try {
                MvcResult r = mockMvc.perform(MockMvcRequestBuilders.get("/api/translation-jobs/" + jobId)
                        .header("Authorization", bearer(caller))).andReturn();
                last[0] = JSON.readTree(body(r));
                String status = last[0].get("status").asText();
                return !status.equals("QUEUED") && !status.equals("RUNNING");
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        return last[0];
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 15_000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) throw new AssertionError("timed out waiting for condition");
            Thread.sleep(50);
        }
    }

    @Test
    void translatesOnClickMarksStaleAfterASourceEditAndRetranslatesOnlyTheStaleField() throws Exception {
        Partner root = tenant("JobFlow");
        User owner = ownerUserOf(root);

        // Chưa bấm gì thì chưa dịch gì; 3 field (giới thiệu, câu hỏi, câu trả lời) đang thiếu fr.
        JsonNode fr = lang(owner, "fr");
        assertThat(fr.get("total").asInt()).isEqualTo(3);
        assertThat(fr.get("missing").asInt()).isEqualTo(3);
        assertThat(fr.get("enabled").asBoolean()).isFalse();
        assertThat(lang(owner, "vi").get("source").asBoolean()).isTrue();
        verifyNoInteractions(aiServiceClient);

        JsonNode job = awaitFinished(owner, startOk(owner, "fr"));
        assertThat(job.get("status").asText()).isEqualTo("DONE");
        assertThat(job.get("total").asInt()).isEqualTo(3);
        assertThat(job.get("done").asInt()).isEqualTo(3);

        // Một lượt gọi AI cho cả 3 field; HTML của câu trả lời được báo là html.
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> sent = ArgumentCaptor.forClass((Class<Map<String, Object>>) (Class<?>) Map.class);
        verify(aiServiceClient, times(1)).translateContent(sent.capture());
        assertThat(sent.getValue()).containsEntry("source_language", "vi").containsEntry("target_language", "fr");
        @SuppressWarnings("unchecked") List<Map<String, Object>> texts = (List<Map<String, Object>>) sent.getValue().get("texts");
        assertThat(texts).hasSize(3);
        assertThat(texts.stream().filter(t -> "html".equals(t.get("format"))).count()).isEqualTo(1);

        Partner reloaded = partnerRepository.findById(root.getId()).orElseThrow();
        assertThat(reloaded.getIntroductionI18n()).containsEntry("fr", "[fr] " + root.getIntroduction())
                .containsEntry("vi", root.getIntroduction());
        // Bấm dịch = bật ngôn ngữ cho khách, và không làm mất ngôn ngữ đã bật từ trước.
        assertThat(reloaded.getTranslationLangs()).contains("en", "fr");
        assertThat(lang(owner, "fr").get("fresh").asInt()).isEqualTo(3);
        assertThat(lang(owner, "en").get("missing").asInt()).isEqualTo(3);

        // Sửa bản gốc: KHÔNG tự dịch lại, bản dịch cũ vẫn còn, chỉ bị đánh dấu lỗi thời.
        Faq faq = faqRepository.findByPartnerIdOrderByDisplayOrderAsc(root.getId()).get(0);
        String oldFrQuestion = faq.getQuestionI18n().get("fr");
        String newQuestion = "Học phí một tháng là bao nhiêu?";
        transactionTemplate.executeWithoutResult(tx -> {
            Faq f = faqRepository.findById(faq.getId()).orElseThrow();
            f.setQuestion(newQuestion);
            faqRepository.save(f);
            publisher.publishEvent(new TranslatableContentSavedEvent("faq", f.getId(), "question", newQuestion, "vi", root.getId()));
        });
        // Listener (async sau commit) chỉ đồng bộ bản gốc vào khoá "vi".
        await(() -> newQuestion.equals(faqRepository.findById(faq.getId()).orElseThrow().getQuestionI18n().get("vi")));
        Faq edited = faqRepository.findById(faq.getId()).orElseThrow();
        assertThat(edited.getQuestionI18n()).containsEntry("fr", oldFrQuestion);
        verify(aiServiceClient, times(1)).translateContent(any());

        JsonNode stale = lang(owner, "fr");
        assertThat(stale.get("stale").asInt()).isEqualTo(1);
        assertThat(stale.get("fresh").asInt()).isEqualTo(2);
        assertThat(stale.get("missing").asInt()).isZero();

        // Dịch lại chỉ gửi đúng field lỗi thời.
        clearInvocations(aiServiceClient);
        assertThat(awaitFinished(owner, startOk(owner, "fr")).get("total").asInt()).isEqualTo(1);
        verify(aiServiceClient, times(1)).translateContent(sent.capture());
        @SuppressWarnings("unchecked") List<Map<String, Object>> again = (List<Map<String, Object>>) sent.getValue().get("texts");
        assertThat(again).hasSize(1);
        assertThat(again.get(0).get("text")).isEqualTo(newQuestion);
        assertThat(lang(owner, "fr").get("fresh").asInt()).isEqualTo(3);
        assertThat(faqRepository.findById(faq.getId()).orElseThrow().getQuestionI18n()).containsEntry("fr", "[fr] " + newQuestion);

        // Không còn gì để dịch: job rỗng xong ngay, không gọi AI.
        clearInvocations(aiServiceClient);
        JsonNode nothing = awaitFinished(owner, startOk(owner, "fr"));
        assertThat(nothing.get("status").asText()).isEqualTo("DONE");
        assertThat(nothing.get("total").asInt()).isZero();
        verifyNoInteractions(aiServiceClient);
    }

    @Test
    void oneJobPerTenantAtATimeAndJobsAreInvisibleToOtherTenants() throws Exception {
        Partner a = tenant("JobLockA");
        Partner b = tenant("JobLockB");
        User ownerA = ownerUserOf(a);
        User ownerB = ownerUserOf(b);

        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        // doAnswer().when(): `when(mock.x(any()))` would call the previous stub with null.
        doAnswer(inv -> {
            entered.countDown();
            release.await(10, TimeUnit.SECONDS);
            return echo(inv.getArgument(0));
        }).when(aiServiceClient).translateContent(any());

        int jobA = startOk(ownerA, "fr");
        assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();

        MvcResult second = startJob(ownerA, "es", null);
        assertThat(second.getResponse().getStatus()).as(body(second)).isEqualTo(409);
        assertThat(body(second)).contains("TRANSLATION_JOB_RUNNING");
        JsonNode status = JSON.readTree(body(getStatus(ownerA, "TENANT")));
        assertThat(status.get("activeJob").get("id").asInt()).isEqualTo(jobA);

        // Tenant khác không đọc được job của A, và không bị khóa theo A.
        MvcResult peek = mockMvc.perform(MockMvcRequestBuilders.get("/api/translation-jobs/" + jobA)
                .header("Authorization", bearer(ownerB))).andReturn();
        assertThat(peek.getResponse().getStatus()).isEqualTo(403);
        assertThat(body(getStatus(ownerB, "TENANT"))).contains("\"activeJob\":null");

        release.countDown();
        assertThat(awaitFinished(ownerA, jobA).get("status").asText()).isEqualTo("DONE");
        // Ổ khóa được thả: bấm lại được.
        assertThat(startJob(ownerA, "es", null).getResponse().getStatus()).isEqualTo(202);
    }

    @Test
    void rejectsUnsupportedSourceAndSystemScopeForTenants() throws Exception {
        Partner root = tenant("JobValidate");
        User owner = ownerUserOf(root);

        assertThat(startJob(owner, "de", null).getResponse().getStatus()).isEqualTo(400);
        assertThat(startJob(owner, "vi", null).getResponse().getStatus()).as("ngôn ngữ nguồn").isEqualTo(400);
        assertThat(startJob(owner, "fr", "SYSTEM").getResponse().getStatus()).isEqualTo(403);
        assertThat(getStatus(owner, "SYSTEM").getResponse().getStatus()).isEqualTo(403);
        assertThat(getStatus(owner, "GLOBAL").getResponse().getStatus()).isEqualTo(400);

        User admin = user("sysadmin", UserRole.SYSTEM_ADMIN);
        MvcResult system = getStatus(admin, "SYSTEM");
        assertThat(system.getResponse().getStatus()).as(body(system)).isEqualTo(200);
        assertThat(JSON.readTree(body(system)).get("languages")).hasSize(8);
        // SYSTEM_ADMIN không có node tenant nên không dịch được "nội dung của tenant".
        assertThat(getStatus(admin, "TENANT").getResponse().getStatus()).isEqualTo(403);
        verifyNoInteractions(aiServiceClient);
    }

    @Test
    void approvalGateKeepsTheTranslationAsADraftUntilApproved() throws Exception {
        Partner root = tenant("JobApproval");
        root.setRequireTranslationApproval(true);
        partnerRepository.save(root);
        User owner = ownerUserOf(root);

        assertThat(awaitFinished(owner, startOk(owner, "en")).get("status").asText()).isEqualTo("DONE");

        Partner reloaded = partnerRepository.findById(root.getId()).orElseThrow();
        assertThat(reloaded.getIntroductionI18n() == null || !reloaded.getIntroductionI18n().containsKey("en"))
                .as("bản dịch chưa duyệt không được hiện trên trang public").isTrue();
        TranslationReview review = translationReviewRepository
                .findByEntityTypeAndEntityIdAndFieldName("partner", root.getId(), "introduction").orElseThrow();
        assertThat(review.getDraftI18n()).containsEntry("en", "[en] " + root.getIntroduction());
        assertThat(review.getSourceText()).isEqualTo(root.getIntroduction());
        assertThat(review.getTranslatedHashes()).containsKey("en");
        // Bản nháp chờ duyệt đã tính là "đã dịch": bấm lại không dịch lại và không tốn thêm token.
        assertThat(lang(owner, "en").get("fresh").asInt()).isEqualTo(3);

        // Duyệt hàng loạt cả 3 hàng (Partner + hai field FAQ): bản nháp thành bản đang hiển thị. Ghi Partner trước rồi FAQ là đúng
        // thứ tự từng làm mất bản ghi Partner (truy vấn @Modifying của FAQ xoá persistence context giữa chừng).
        List<TranslationReview> rows = translationReviewRepository.findByPartnerIdIn(List.of(root.getId()));
        assertThat(rows).hasSize(3);
        String ids = rows.stream().sorted(java.util.Comparator.comparing((TranslationReview r) -> !"partner".equals(r.getEntityType())))
                .map(r -> String.valueOf(r.getId())).collect(java.util.stream.Collectors.joining(","));
        MvcResult approve = mockMvc.perform(MockMvcRequestBuilders.post("/api/translation-reviews/approve-all")
                .contentType(MediaType.APPLICATION_JSON).content("[" + ids + "]")
                .header("Authorization", bearer(owner))).andReturn();
        assertThat(approve.getResponse().getStatus()).as(body(approve)).isEqualTo(200);
        assertThat(JSON.readTree(body(approve)).get("approved").asInt()).isEqualTo(3);
        assertThat(partnerRepository.findById(root.getId()).orElseThrow().getIntroductionI18n())
                .containsEntry("en", "[en] " + root.getIntroduction());
        Faq approvedFaq = faqRepository.findByPartnerIdOrderByDisplayOrderAsc(root.getId()).get(0);
        assertThat(approvedFaq.getQuestionI18n()).containsEntry("en", "[en] Học phí bao nhiêu?");
    }

    @Test
    void aiServiceDownFailsTheJobCleanlyAndFreesTheLock() throws Exception {
        Partner root = tenant("JobDown");
        User owner = ownerUserOf(root);
        doThrow(AiServiceException.unavailable()).when(aiServiceClient).translateContent(any());

        JsonNode job = awaitFinished(owner, startOk(owner, "fr"));
        assertThat(job.get("status").asText()).isEqualTo("FAILED");
        assertThat(job.get("done").asInt()).isZero();
        assertThat(job.get("failed").asInt()).isEqualTo(job.get("total").asInt()).isEqualTo(3);
        assertThat(job.get("error").asText()).isNotBlank();
        // Lỗi KHÔNG được ghi chữ gốc làm "bản dịch": còn nguyên 3 field thiếu.
        assertThat(lang(owner, "fr").get("missing").asInt()).isEqualTo(3);
        assertThat(partnerRepository.findById(root.getId()).orElseThrow().getIntroductionI18n() == null
                || !partnerRepository.findById(root.getId()).orElseThrow().getIntroductionI18n().containsKey("fr")).isTrue();

        // Hồi phục: AI chạy lại được thì bấm lại dịch bình thường.
        doAnswer(inv -> echo(inv.getArgument(0))).when(aiServiceClient).translateContent(any());
        assertThat(awaitFinished(owner, startOk(owner, "fr")).get("status").asText()).isEqualTo("DONE");
    }

    @Test
    void retryOnAReviewRowRunsAJobForThatFieldOnly() throws Exception {
        Partner root = tenant("JobRetry");
        User owner = ownerUserOf(root);
        awaitFinished(owner, startOk(owner, "fr"));
        TranslationReview review = translationReviewRepository
                .findByEntityTypeAndEntityIdAndFieldName("partner", root.getId(), "introduction").orElseThrow();

        // Đổi bản gốc rồi bấm "Dịch lại" ở trang duyệt.
        String newIntro = "Giới thiệu mới " + uid();
        transactionTemplate.executeWithoutResult(tx -> {
            Partner p = partnerRepository.findById(root.getId()).orElseThrow();
            p.setIntroduction(newIntro);
            partnerRepository.save(p);
            publisher.publishEvent(new TranslatableContentSavedEvent("partner", p.getId(), "introduction", newIntro, "vi", p.getId()));
        });
        await(() -> {
            var i18n = partnerRepository.findById(root.getId()).orElseThrow().getIntroductionI18n();
            return i18n != null && newIntro.equals(i18n.get("vi"));
        });
        clearInvocations(aiServiceClient);

        MvcResult retry = mockMvc.perform(MockMvcRequestBuilders.post("/api/translation-reviews/" + review.getId() + "/retry")
                .header("Authorization", bearer(owner))).andReturn();
        assertThat(retry.getResponse().getStatus()).as(body(retry)).isEqualTo(202);
        JsonNode job = awaitFinished(owner, JSON.readTree(body(retry)).get("id").asInt());
        assertThat(job.get("status").asText()).isEqualTo("DONE");
        assertThat(job.get("total").asInt()).as("chỉ field này, chỉ ngôn ngữ đã bật (en, fr) đang thiếu/lỗi thời").isGreaterThanOrEqualTo(1);
        assertThat(partnerRepository.findById(root.getId()).orElseThrow().getIntroductionI18n())
                .containsEntry("fr", "[fr] " + newIntro);
    }
}
