package com.roomix.api.entity.enums;

/** Acciones del administrador que quedan en la bitácora (admin_actions, V14). */
public enum AdminActionType {
    ROOM_APPROVED,
    ROOM_REJECTED,
    ROOM_EDITED,
    ROOM_STATUS_CHANGED,
    ROOM_LOCATION_CHANGED,
    ROOM_DELETED,
    USER_SUSPENDED,
    USER_REACTIVATED,
    USER_ROLE_CHANGED,
    PUBLICATION_FEE_UPDATED,
    REVIEW_DELETED,
    REFUND_MARKED
}
