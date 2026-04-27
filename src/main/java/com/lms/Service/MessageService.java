package com.lms.Service;

import com.lms.Common.PageResult;
import com.lms.Model.Entity.Message;

import java.util.List;

public interface MessageService {
    // 发送系统消息
    void sendSystemMessage(String title, String content, String receiverType, List<Long> receiverIds);

    // 查询系统消息列表
    PageResult getSystemMessages(Integer page, Integer size);

    // 标记消息为已读
    void markAsRead(Long messageId);

    // 删除消息
    void deleteMessage(Long messageId);

    // 查询未读消息数量
    Long getUnreadCount();
}
