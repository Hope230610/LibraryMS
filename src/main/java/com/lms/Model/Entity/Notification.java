package com.lms.Model.Entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Notification implements Serializable {
    private Long notificationId;
    private Long senderId;  // 发送者ID，系统通知为0
    private Long receiverId;  // 接收者ID，ALL时为null
    private String receiverType;  // ALL, USER, ADMIN
    private String title;
    private String content;
    private String status;  // UNREAD, READ
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
