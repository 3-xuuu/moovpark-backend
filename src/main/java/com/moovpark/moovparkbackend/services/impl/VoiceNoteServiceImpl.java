package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.response.VoiceNoteResponses.Draft;
import com.moovpark.moovparkbackend.dto.response.VoiceNoteResponses.Item;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.services.VoiceNoteService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class VoiceNoteServiceImpl implements VoiceNoteService {
    @PersistenceContext private EntityManager entityManager;
    private final AiServiceClient aiServiceClient;
    private final ObjectMapper objectMapper;

    @Override @Transactional
    public Draft draft(Integer rootId, Integer teacherId, Integer scheduleId, String transcript) {
        Number owned = (Number) entityManager.createNativeQuery("""
                SELECT COUNT(*) FROM class_schedules s JOIN partners p ON p.id=s.partner_id
                WHERE s.id=:scheduleId AND s.teacher_id=:teacherId
                  AND (p.id=:rootId OR p.parent_id=:rootId)
                """).setParameter("scheduleId", scheduleId).setParameter("teacherId", teacherId)
                .setParameter("rootId", rootId).getSingleResult();
        if (owned.longValue() != 1) throw new BusinessException("Session is outside teacher scope.");
        entityManager.createNativeQuery("SELECT pg_advisory_xact_lock(:key)")
                .setParameter("key", ((long) rootId << 32) ^ scheduleId).getSingleResult();
        @SuppressWarnings("unchecked") List<Object[]> existing = entityManager.createNativeQuery("""
                SELECT transcript, notes_json::text FROM voice_note_drafts
                WHERE root_tenant_id=:rootId AND teacher_id=:teacherId AND class_schedule_id=:scheduleId
                """).setParameter("rootId",rootId).setParameter("teacherId",teacherId)
                .setParameter("scheduleId",scheduleId).getResultList();
        if (!existing.isEmpty()) {
            try {
                List<Item> saved = objectMapper.readValue(String.valueOf(existing.get(0)[1]),
                        objectMapper.getTypeFactory().constructCollectionType(List.class, Item.class));
                return new Draft(scheduleId, String.valueOf(existing.get(0)[0]), saved);
            } catch (Exception error) { throw new BusinessException("Stored voice-note draft is invalid."); }
        }
        @SuppressWarnings("unchecked") List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT st.id, st.full_name FROM class_schedules s
                JOIN student_classes sc ON sc.class_id=s.class_id AND sc.is_withdrawn=FALSE
                JOIN students st ON st.id=sc.student_id WHERE s.id=:scheduleId ORDER BY st.id
                """).setParameter("scheduleId", scheduleId).getResultList();
        if (rows.isEmpty()) throw new BusinessException("Session roster is empty.");
        Map<String, Object[]> aliases = new LinkedHashMap<>();
        String masked = transcript.trim();
        for (int index=0; index<rows.size(); index++) {
            Object[] row=rows.get(index); String alias="S"+(index+1); aliases.put(alias,row);
            String name=String.valueOf(row[1]);
            masked=masked.replaceAll("(?iu)\\b"+java.util.regex.Pattern.quote(name)+"\\b", alias);
            String[] parts=name.trim().split("\\s+");
            String shortName=parts[parts.length-1];
            long duplicates=rows.stream().filter(r -> String.valueOf(r[1]).toLowerCase(Locale.ROOT).endsWith(" "+shortName.toLowerCase(Locale.ROOT))).count();
            if (duplicates==1) masked=masked.replaceAll("(?iu)\\b"+java.util.regex.Pattern.quote(shortName)+"\\b", alias);
        }
        if (aliases.keySet().stream().noneMatch(masked::contains)) throw new BusinessException("Transcript does not mention a roster student.");
        JsonNode ai=aiServiceClient.voiceNotes(Map.of("root_id",rootId,"partner_id",rootId,"session_id",scheduleId,"transcript",masked,"roster_aliases",aliases.keySet()));
        List<Item> notes=new ArrayList<>();
        for (JsonNode node: ai.path("notes")) {
            Object[] row=aliases.get(node.path("student_alias").asText());
            if (row!=null) notes.add(new Item(((Number)row[0]).intValue(),String.valueOf(row[1]),node.path("note").asText()));
        }
        if (notes.isEmpty()) throw new BusinessException("AI could not match any student notes.");
        try {
            entityManager.createNativeQuery("""
                    INSERT INTO voice_note_drafts(root_tenant_id,teacher_id,class_schedule_id,transcript,notes_json)
                    VALUES (:rootId,:teacherId,:scheduleId,:transcript,CAST(:notes AS jsonb))
                    """).setParameter("rootId",rootId).setParameter("teacherId",teacherId)
                    .setParameter("scheduleId",scheduleId).setParameter("transcript",transcript)
                    .setParameter("notes",objectMapper.writeValueAsString(notes)).executeUpdate();
        } catch (Exception error) { throw new BusinessException("Cannot persist voice-note draft."); }
        return new Draft(scheduleId, transcript, List.copyOf(notes));
    }
}
