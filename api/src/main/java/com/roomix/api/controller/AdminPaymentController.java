package com.roomix.api.controller;

import com.roomix.api.dto.common.ApiResponseDto;
import com.roomix.api.dto.request.PublicationFeeRequestDto;
import com.roomix.api.dto.response.AdminPaymentDto;
import com.roomix.api.dto.response.PaymentGatewayStatusDto;
import com.roomix.api.dto.response.PublicationFeeSettingsDto;
import com.roomix.api.service.AdminPaymentService;
import com.roomix.api.service.PaymentService;
import com.roomix.api.service.PublicationFeeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/payments")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Administrador General")
public class AdminPaymentController {

    private final PaymentService paymentService;
    private final PublicationFeeService publicationFees;
    private final AdminPaymentService adminPayments;

    @GetMapping("/gateway")
    @Operation(summary = "Estado de la pasarela de pagos (Mercado Pago)",
            description = "Cuenta que cobra (prueba o real), medios de pago activos, URLs de vuelta y webhook, "
                    + "totales y cobros que hay que reembolsar. Nunca devuelve credenciales.")
    public ResponseEntity<ApiResponseDto<PaymentGatewayStatusDto>> gatewayStatus() {
        return ResponseEntity.ok(ApiResponseDto.success("Estado de la pasarela de pagos", paymentService.getGatewayStatus()));
    }

    @GetMapping("/history")
    @Operation(summary = "Historial de cobros",
            description = "Reservas y publicaciones cobradas o por cobrar, de la más reciente a la más antigua, con quién "
                    + "paga y los cobros que hubo que devolver. Solo lee la base de datos, no consulta a Mercado Pago.")
    public ResponseEntity<ApiResponseDto<List<AdminPaymentDto>>> history(@RequestParam(defaultValue = "300") int limit) {
        return ResponseEntity.ok(ApiResponseDto.success("Historial de cobros", adminPayments.paymentHistory(limit)));
    }

    @PostMapping("/refunds/{providerPaymentId}/returned")
    @Operation(summary = "Marcar un cobro como devuelto",
            description = "Para cuando el dinero ya se devolvió desde Mercado Pago y su aviso no llegó a RoomiGo. "
                    + "Sale de «Cobros por reembolsar» y queda en la bitácora.")
    public ResponseEntity<ApiResponseDto<Void>> markRefundReturned(
            @PathVariable String providerPaymentId, Authentication authentication) {
        adminPayments.markRefundReturned(providerPaymentId, authentication.getName());
        return ResponseEntity.ok(ApiResponseDto.success("Cobro marcado como devuelto", null));
    }

    @GetMapping("/publication-fee")
    @Operation(summary = "Tarifa de publicación vigente")
    public ResponseEntity<ApiResponseDto<PublicationFeeSettingsDto>> publicationFee() {
        return ResponseEntity.ok(ApiResponseDto.success("Tarifa de publicación", publicationFees.getSettings()));
    }

    @PutMapping("/publication-fee")
    @Operation(summary = "Cambiar la tarifa de publicación",
            description = "Precio por publicación (0 = gratis) y si la primera publicación de cada cuenta es gratis. "
                    + "Las publicaciones que aún no pagan pasan al nuevo precio; con precio 0 quedan cubiertas.")
    public ResponseEntity<ApiResponseDto<PublicationFeeSettingsDto>> updatePublicationFee(
            @Valid @RequestBody PublicationFeeRequestDto request, Authentication authentication) {
        return ResponseEntity.ok(ApiResponseDto.success("Tarifa de publicación actualizada",
                publicationFees.updateSettings(request, authentication.getName())));
    }
}
