package com.roomix.api.controller;

import com.roomix.api.dto.common.ApiResponseDto;
import com.roomix.api.dto.response.PaymentGatewayStatusDto;
import com.roomix.api.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/payments")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Administrador General")
public class AdminPaymentController {

    private final PaymentService paymentService;

    @GetMapping("/gateway")
    @Operation(summary = "Estado de la pasarela de pagos (Mercado Pago)",
            description = "Cuenta que cobra (prueba o real), medios de pago activos, URLs de vuelta y webhook, "
                    + "totales y cobros que hay que reembolsar. Nunca devuelve credenciales.")
    public ResponseEntity<ApiResponseDto<PaymentGatewayStatusDto>> gatewayStatus() {
        return ResponseEntity.ok(ApiResponseDto.success("Estado de la pasarela de pagos", paymentService.getGatewayStatus()));
    }
}
