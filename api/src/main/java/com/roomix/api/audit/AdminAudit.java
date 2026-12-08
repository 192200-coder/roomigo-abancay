package com.roomix.api.audit;

import com.roomix.api.entity.AdminAction;
import com.roomix.api.entity.enums.AdminActionType;
import com.roomix.api.repository.AdminActionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Registra en la bitácora lo que hace el administrador. Se llama dentro de la transacción de la acción: si la
 * acción falla, tampoco queda el registro.
 */
@Component
@RequiredArgsConstructor
public class AdminAudit {

    public static final String ROOM = "ROOM";
    public static final String USER = "USER";
    public static final String REVIEW = "REVIEW";
    public static final String PAYMENT = "PAYMENT";
    public static final String SETTINGS = "SETTINGS";

    private final AdminActionRepository repository;

    public void record(String adminEmail, AdminActionType action, String targetType, Long targetId,
                       String targetLabel, String detail) {
        repository.save(AdminAction.builder()
                .adminEmail(adminEmail)
                .action(action)
                .targetType(targetType)
                .targetId(targetId)
                .targetLabel(clip(targetLabel, 150))
                .detail(clip(detail, 300))
                .build());
    }

    private static String clip(String text, int max) {
        if (text == null) return null;
        String clean = text.strip();
        return clean.length() <= max ? clean : clean.substring(0, max - 1) + "…";
    }
}
