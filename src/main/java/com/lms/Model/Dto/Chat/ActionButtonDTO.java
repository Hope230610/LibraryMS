package com.lms.Model.Dto.Chat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActionButtonDTO {
    private String type;       // "confirm_borrow", "confirm_return", "confirm_renew"
    private String label;
    private Long bookId;
    private Long recordId;
    private Map<String, Object> params;
}
