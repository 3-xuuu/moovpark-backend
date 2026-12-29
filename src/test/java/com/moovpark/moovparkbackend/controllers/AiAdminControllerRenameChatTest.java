package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.quota.AiCreditBalanceService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** NEW-J-25: đổi tên hội thoại mà thiếu tiêu đề phải trả lỗi 400, không phải 500. */
class AiAdminControllerRenameChatTest {

    @Test
    void missingOrBlankTitleIsRefusedBeforeCallingAiService() {
        AiServiceClient ai = mock(AiServiceClient.class);
        CallerContextService contexts = mock(CallerContextService.class);
        User owner = new User();
        when(contexts.resolve(owner)).thenReturn(new CallerContext(CallerContext.Persona.ROOT_OWNER,
                1, 1, true, null, null, true, "node", "root", List.of(), null, null, List.of()));
        AiAdminController controller = new AiAdminController(ai, contexts, mock(AiCreditBalanceService.class));

        for (Map<String, String> body : List.of(Map.<String, String>of(), Map.of("title", "  "))) {
            assertThatThrownBy(() -> controller.renameChat(owner, "c1", body)).isInstanceOf(BusinessException.class);
        }
        verifyNoInteractions(ai);
    }
}
