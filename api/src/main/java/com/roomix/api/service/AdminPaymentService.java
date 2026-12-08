package com.roomix.api.service;

import com.roomix.api.dto.response.AdminPaymentDto;

import java.util.List;

/** Historial de cobros y reembolsos para el administrador. */
public interface AdminPaymentService {

    /** Cobros del más reciente al más antiguo (como máximo {@code limit}), con sus reembolsos. */
    List<AdminPaymentDto> paymentHistory(int limit);

    /**
     * Marca como devuelto un cobro por reembolsar, para cuando la devolución se hizo en Mercado Pago y su aviso
     * no llegó. Queda en la bitácora.
     */
    void markRefundReturned(String providerPaymentId, String adminEmail);
}
