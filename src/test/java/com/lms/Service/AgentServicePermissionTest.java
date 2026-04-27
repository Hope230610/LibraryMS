package com.lms.Service;

import com.lms.Client.LlmClient;
import com.lms.Mapper.AccountMapper;
import com.lms.Model.Dto.Chat.ChatConfirmDTO;
import com.lms.Model.Dto.Chat.ChatResponseDTO;
import com.lms.Model.Entity.Users;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AgentServicePermissionTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private AccountMapper accountMapper;

    @Mock
    private BorrowService borrowService;

    @Mock
    private LlmClient llmClient;

    private AgentService agentService;

    @BeforeEach
    void setUp() throws Exception {
        agentService = new AgentService(redisTemplate);
        setField("accountMapper", accountMapper);
        setField("borrowService", borrowService);
        setField("llmClient", llmClient);
    }

    @Test
    void processMessage_userForbiddenTopic_returnsAdminOnlyMessage() {
        Long userId = 1L;
        when(accountMapper.getUserById(userId)).thenReturn(
                Users.builder().userId(userId).role("USER").build()
        );

        ChatResponseDTO response = agentService.processMessage(userId, "请帮我做用户管理", "session-1");

        assertEquals("抱歉，该功能仅供管理员使用", response.getReply());
        assertEquals("session-1", response.getSessionId());
        verifyNoInteractions(llmClient);
    }

    @Test
    void processMessage_unknownRole_returnsPermissionDenied() {
        Long userId = 2L;
        when(accountMapper.getUserById(userId)).thenReturn(
                Users.builder().userId(userId).role("GUEST").build()
        );

        ChatResponseDTO response = agentService.processMessage(userId, "你好", "session-2");

        assertEquals("抱歉，您的角色暂无权限使用此功能", response.getReply());
        assertEquals("session-2", response.getSessionId());
        verifyNoInteractions(llmClient);
    }

    @Test
    void executeConfirmAction_unknownRole_returnsPermissionDeniedAndNoBorrowCall() {
        Long userId = 3L;
        when(accountMapper.getUserById(userId)).thenReturn(
                Users.builder().userId(userId).role("GUEST").build()
        );

        ChatConfirmDTO request = new ChatConfirmDTO();
        request.setActionType("confirm_borrow");
        request.setSessionId("session-3");
        request.setBookId(100L);

        ChatResponseDTO response = agentService.executeConfirmAction(userId, request);

        assertEquals("抱歉，您的角色暂无权限使用此功能", response.getReply());
        assertEquals("session-3", response.getSessionId());
        verifyNoInteractions(borrowService);
    }

    @Test
    void executeConfirmAction_onServiceError_returnsSanitizedMessage() {
        Long userId = 4L;
        when(accountMapper.getUserById(userId)).thenReturn(
                Users.builder().userId(userId).role("USER").build()
        );
        doThrow(new RuntimeException("database exploded")).when(borrowService).userApplyBorrow(101L, 30);

        ChatConfirmDTO request = new ChatConfirmDTO();
        request.setActionType("confirm_borrow");
        request.setSessionId("session-4");
        request.setBookId(101L);

        ChatResponseDTO response = agentService.executeConfirmAction(userId, request);

        assertEquals("操作失败，请稍后重试", response.getReply());
        assertEquals("session-4", response.getSessionId());
        assertFalse(response.getReply().contains("database exploded"));
    }

    private void setField(String fieldName, Object value) throws Exception {
        Field field = AgentService.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(agentService, value);
    }
}
