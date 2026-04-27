package com.lms.Model.Dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 安全审计#6: 通知发送请求DTO，替代Map接收输入
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SendNotificationDTO {

    @NotBlank(message = "标题不能为空")
    @Size(max = 200, message = "标题长度不能超过200")
    private String title;

    @NotBlank(message = "内容不能为空")
    @Size(max = 2000, message = "内容长度不能超过2000")
    private String content;

    @NotBlank(message = "receiverType不能为空")
    @Pattern(regexp = "ALL|ADMIN|USER", message = "receiverType必须为ALL、ADMIN或USER")
    private String receiverType;

    private List<Long> receiverIds;
}
