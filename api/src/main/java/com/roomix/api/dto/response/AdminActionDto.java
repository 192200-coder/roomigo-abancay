package com.roomix.api.dto.response;

import com.roomix.api.entity.enums.AdminActionType;
import lombok.*;

import java.time.LocalDateTime;

/** Una entrada de la bitácora del administrador. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminActionDto {
    private Long id;
    private String adminEmail;
    private AdminActionType action;
    private String targetType;
    private Long targetId;
    private String targetLabel;
    private String detail;
    private LocalDateTime createdAt;
}
