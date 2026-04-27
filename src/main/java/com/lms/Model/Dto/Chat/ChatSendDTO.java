package com.lms.Model.Dto.Chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ChatSendDTO {
    @NotBlank(message = "消息不能为空")
    @Size(max = 500, message = "消息长度不能超过500字符")
    private String message;
    private String sessionId;
}
