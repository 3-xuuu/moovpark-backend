package com.moovpark.moovparkbackend.services.migration;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Khoá hợp đồng của {@link MigrationMessage}: FE dịch theo code + params, file Excel tải về dùng bản en/vi trong enum.
 * Thêm mã mới mà quên bản Việt, hoặc đặt tên tham số lệch giữa hai bản, thì test này đỏ.
 */
class MigrationMessageTest {

    @Test
    void everyCodeHasBothLanguagesWithTheSamePlaceholders() {
        for (MigrationMessage m : MigrationMessage.values()) {
            assertThat(m.englishTemplate()).as("%s en", m).isNotBlank();
            assertThat(m.vietnameseTemplate()).as("%s vi", m).isNotBlank();
            assertThat(MigrationMessage.placeholders(m.vietnameseTemplate()))
                    .as("%s: vi và en phải dùng cùng tham số", m)
                    .isEqualTo(MigrationMessage.placeholders(m.englishTemplate()));
        }
    }

    @Test
    void rendersEveryPlaceholderInBothLanguages() {
        for (MigrationMessage m : MigrationMessage.values()) {
            Map<String, String> params = new LinkedHashMap<>();
            for (String p : MigrationMessage.placeholders(m.englishTemplate())) params.put(p, "X-" + p);
            assertThat(m.english(params)).as("%s en", m).doesNotContain("{").doesNotContain("}");
            assertThat(m.vietnamese(params)).as("%s vi", m).doesNotContain("{").doesNotContain("}");
        }
    }

    @Test
    void englishKeepsTheOriginalSentencesAndVietnameseTranslatesTheMatchWord() {
        MigrationMessage.Msg msg = MigrationMessage.PARENT_LINKED.msg("existing", "\"Hoa\"", "by", "phone");
        assertThat(msg.code().english(msg.params())).isEqualTo("Linked to existing parent \"Hoa\" (same phone).");
        assertThat(msg.code().vietnamese(msg.params())).isEqualTo("Đã gắn vào phụ huynh có sẵn \"Hoa\" (cùng SĐT).");
    }

    @Test
    void anonymousExistingParentDoesNotLeaveDoubleSpaces() {
        MigrationMessage.Msg msg = MigrationMessage.PARENT_LINKED.msg("existing", "", "by", "email");
        assertThat(msg.code().english(msg.params())).isEqualTo("Linked to existing parent (same email).");
    }

    @Test
    void textPicksVietnameseOnlyForViAndFallsBackToEnglish() {
        MigrationMessage.Msg msg = MigrationMessage.STUDENT_NAME_REQUIRED.msg();
        assertThat(msg.code().text("vi", msg.params())).isEqualTo("Thiếu tên học viên.");
        assertThat(msg.code().text("th", msg.params())).isEqualTo("Student name is required.");
        assertThat(msg.code().text(null, msg.params())).isEqualTo("Student name is required.");
    }

    @Test
    void fixFieldsPointAtRealFieldsAndEveryUserFixableErrorHasThem() {
        for (MigrationMessage m : MigrationMessage.values()) {
            for (String key : m.fixFields()) {
                assertThat(MigrationField.fromKey(key)).as("%s -> %s", m, key).isNotNull();
            }
        }
        // Lỗi mà người dùng sửa được bằng cách gõ lại một trường phải chỉ ra trường đó (form sửa dòng dựa vào đây).
        assertThat(MigrationMessage.PARENT_CONTACT_REQUIRED.fixFields()).containsExactly("parent.phone", "parent.email");
        assertThat(MigrationMessage.STUDENT_DOB_UNREADABLE.fixFields()).containsExactly("student.dob");
        // Lỗi không gắn với một trường (ngoại lệ hệ thống) thì không có.
        assertThat(MigrationMessage.UNEXPECTED.fixFields()).isEmpty();
    }

    @Test
    void oddParamCountIsRejected() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> MigrationMessage.STUDENT_DOB_UNREADABLE.msg("value"));
    }
}
