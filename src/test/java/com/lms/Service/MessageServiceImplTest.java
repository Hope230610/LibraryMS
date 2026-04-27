package com.lms.Service;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.MessageMapper;
import com.lms.Mapper.AccountMapper;
import com.lms.Model.Entity.Message;
import com.lms.Model.Entity.Users;
import com.lms.Service.impl.MessageServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * MessageService 全面测试
 * 覆盖：发送消息、获取消息、标记已读、删除消息、未读计数
 */
@ExtendWith(MockitoExtension.class)
class MessageServiceImplTest {

    @Mock
    private MessageMapper messageMapper;
    @Mock
    private AccountMapper accountMapper;

    @InjectMocks
    private MessageServiceImpl messageService;

    private static final Long USER_ID = 2L;

    private void setAuthenticatedUser(Long userId, String role) {
        var auth = new UsernamePasswordAuthenticationToken(
                userId, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @BeforeEach
    void setUp() {
        setAuthenticatedUser(USER_ID, "USER");
    }

    // ==================== sendSystemMessage 测试 ====================

    @Test
    void sendSystemMessage_toAdmins_savesMessages() {
        Users admin1 = Users.builder().userId(10L).username("admin1").role("ADMIN").build();
        Users admin2 = Users.builder().userId(11L).username("admin2").role("ADMIN").build();

        when(accountMapper.selectByRole("ADMIN")).thenReturn(List.of(admin1, admin2));

        messageService.sendSystemMessage("测试标题", "测试内容", "ADMIN", null);

        verify(messageMapper).batchInsert(anyList());
    }

    @Test
    void sendSystemMessage_toAll_savesMessages() {
        Users user1 = Users.builder().userId(10L).username("user1").role("USER").build();
        Users user2 = Users.builder().userId(11L).username("user2").role("USER").build();

        when(accountMapper.selectAll()).thenReturn(List.of(user1, user2));

        messageService.sendSystemMessage("公告", "内容", "ALL", null);

        verify(messageMapper).batchInsert(anyList());
    }

    @Test
    void sendSystemMessage_toSpecificUsers_savesMessages() {
        Users user1 = Users.builder().userId(20L).username("user1").role("USER").build();

        when(accountMapper.getUserById(20L)).thenReturn(user1);

        messageService.sendSystemMessage("标题", "内容", "USER", List.of(20L));

        verify(messageMapper).batchInsert(anyList());
    }

    @Test
    void sendSystemMessage_emptyTitle_throwsException() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> messageService.sendSystemMessage("", "内容", "ADMIN", null));
        assertEquals("标题不能为空", ex.getMessage());
    }

    @Test
    void sendSystemMessage_nullReceiverType_throwsException() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> messageService.sendSystemMessage("标题", "内容", null, null));
        assertEquals("receiverType不能为空", ex.getMessage());
    }

    @Test
    void sendSystemMessage_invalidReceiverType_throwsException() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> messageService.sendSystemMessage("标题", "内容", "INVALID", null));
        assertEquals("非法receiverType", ex.getMessage());
    }

    // ==================== deleteMessage 测试 ====================

    @Test
    void deleteMessage_normalUser_callsDeleteWithUserId() {
        setAuthenticatedUser(USER_ID, "USER");
        when(messageMapper.deleteById(1L, USER_ID)).thenReturn(1);

        messageService.deleteMessage(1L);

        verify(messageMapper).deleteById(1L, USER_ID);
    }

    @Test
    void deleteMessage_admin_callsDeleteAny() {
        setAuthenticatedUser(ADMIN_ID(), "ADMIN");
        when(messageMapper.deleteAnyById(1L)).thenReturn(1);

        messageService.deleteMessage(1L);

        verify(messageMapper).deleteAnyById(1L);
    }

    @Test
    void deleteMessage_notFound_throwsException() {
        when(messageMapper.deleteById(999L, USER_ID)).thenReturn(0);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> messageService.deleteMessage(999L));
        assertEquals("消息不存在或无权限", ex.getMessage());
    }

    // ==================== markAsRead 测试 ====================

    @Test
    void markAsRead_success_updatesStatus() {
        when(messageMapper.markAsRead(1L, USER_ID)).thenReturn(1);

        messageService.markAsRead(1L);

        verify(messageMapper).markAsRead(1L, USER_ID);
    }

    @Test
    void markAsRead_notFound_throwsException() {
        when(messageMapper.markAsRead(999L, USER_ID)).thenReturn(0);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> messageService.markAsRead(999L));
        assertEquals("消息不存在或无权限", ex.getMessage());
    }

    // ==================== getUnreadCount 测试 ====================

    @Test
    void getUnreadCount_returnsCount() {
        when(messageMapper.countUnread(USER_ID)).thenReturn(5L);

        Long count = messageService.getUnreadCount();

        assertEquals(5L, count);
    }

    private static Long ADMIN_ID() { return 1L; }
}
