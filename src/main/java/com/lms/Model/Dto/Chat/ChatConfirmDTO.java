package com.lms.Model.Dto.Chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class ChatConfirmDTO {
    @NotBlank(message = "操作类型不能为空")
    @Pattern(regexp = "confirm_borrow|confirm_return|confirm_renew", message = "无效的操作类型")
    private String actionType;

    @NotBlank(message = "会话ID不能为空")
    private String sessionId;

    private Long bookId;
    private Long recordId;

    @Min(value = 1, message = "续借天数不能小于1天")
    @Max(value = 60, message = "续借天数不能超过60天")
    private Integer extendDays;
}
