package com.lms.Service;

import com.lms.Common.PageResult;
import com.lms.Model.Entity.Notification;

import java.util.List;

public interface NotificationService {
    // 发送通知
    void sendNotification(String title, String content, String receiverType, List<Long> receiverIds);

    // 查询通知列表
    PageResult getNotifications(Integer page, Integer size);

    // 标记通知为已读
    void markAsRead(Long notificationId);

    // 删除通知
    void deleteNotification(Long notificationId);

    // 查询未读通知数量
    Long getUnreadCount();
}
