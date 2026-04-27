package com.lms.Service;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.NotificationMapper;
import com.lms.Mapper.AccountMapper;
import com.lms.Model.Entity.Notification;
import com.lms.Model.Entity.Users;
import com.lms.Service.impl.NotificationServiceImpl;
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
 * NotificationService 全面测试
 * 覆盖：发送通知、获取通知、标记已读、删除通知、未读计数
 */
@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock
    private NotificationMapper notificationMapper;
    @Mock
    private AccountMapper accountMapper;

    @InjectMocks
    private NotificationServiceImpl notificationService;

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

    // ==================== sendNotification 测试 ====================

    @Test
    void sendNotification_toAdmins_savesNotifications() {
        Users admin1 = Users.builder().userId(10L).username("admin1").role("ADMIN").build();
        Users admin2 = Users.builder().userId(11L).username("admin2").role("ADMIN").build();

        when(accountMapper.selectByRole("ADMIN")).thenReturn(List.of(admin1, admin2));

        notificationService.sendNotification("测试标题", "测试内容", "ADMIN", null);

        verify(notificationMapper).batchInsert(anyList());
    }

    @Test
    void sendNotification_toAll_savesNotifications() {
        Users user1 = Users.builder().userId(10L).username("user1").role("USER").build();
        Users user2 = Users.builder().userId(11L).username("user2").role("USER").build();

        when(accountMapper.selectAll()).thenReturn(List.of(user1, user2));

        notificationService.sendNotification("公告", "内容", "ALL", null);

        verify(notificationMapper).batchInsert(anyList());
    }

    @Test
    void sendNotification_toSpecificUsers_savesNotifications() {
        Users user1 = Users.builder().userId(20L).username("user1").role("USER").build();

        when(accountMapper.getUserById(20L)).thenReturn(user1);

        notificationService.sendNotification("标题", "内容", "USER", List.of(20L));

        verify(notificationMapper).batchInsert(anyList());
    }

    @Test
    void sendNotification_emptyTitle_throwsException() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> notificationService.sendNotification("", "内容", "ADMIN", null));
        assertEquals("标题不能为空", ex.getMessage());
    }

    @Test
    void sendNotification_nullReceiverType_throwsException() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> notificationService.sendNotification("标题", "内容", null, null));
        assertEquals("receiverType不能为空", ex.getMessage());
    }

    @Test
    void sendNotification_invalidReceiverType_throwsException() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> notificationService.sendNotification("标题", "内容", "INVALID", null));
        assertEquals("非法receiverType", ex.getMessage());
    }

    // ==================== deleteNotification 测试 ====================

    @Test
    void deleteNotification_normalUser_callsDeleteWithUserId() {
        setAuthenticatedUser(USER_ID, "USER");
        when(notificationMapper.deleteById(1L, USER_ID)).thenReturn(1);

        notificationService.deleteNotification(1L);

        verify(notificationMapper).deleteById(1L, USER_ID);
    }

    @Test
    void deleteNotification_admin_callsDeleteAny() {
        setAuthenticatedUser(ADMIN_ID(), "ADMIN");
        when(notificationMapper.deleteAnyById(1L)).thenReturn(1);

        notificationService.deleteNotification(1L);

        verify(notificationMapper).deleteAnyById(1L);
    }

    @Test
    void deleteNotification_notFound_throwsException() {
        when(notificationMapper.deleteById(999L, USER_ID)).thenReturn(0);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> notificationService.deleteNotification(999L));
        assertEquals("通知不存在或无权限", ex.getMessage());
    }

    // ==================== markAsRead 测试 ====================

    @Test
    void markAsRead_success_updatesStatus() {
        when(notificationMapper.markAsRead(1L, USER_ID)).thenReturn(1);

        notificationService.markAsRead(1L);

        verify(notificationMapper).markAsRead(1L, USER_ID);
    }

    @Test
    void markAsRead_notFound_throwsException() {
        when(notificationMapper.markAsRead(999L, USER_ID)).thenReturn(0);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> notificationService.markAsRead(999L));
        assertEquals("通知不存在或无权限", ex.getMessage());
    }

    // ==================== getUnreadCount 测试 ====================

    @Test
    void getUnreadCount_returnsCount() {
        when(notificationMapper.countUnread(USER_ID)).thenReturn(3L);

        Long count = notificationService.getUnreadCount();

        assertEquals(3L, count);
    }

    private static Long ADMIN_ID() { return 1L; }
}
