package com.roomix.api.payment;

import com.roomix.api.exception.PaymentGatewayException;
import com.roomix.api.exception.PaymentUnavailableException;
import com.roomix.api.payment.MercadoPagoModels.AccountInfo;
import com.roomix.api.payment.MercadoPagoModels.PaymentMethodInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Datos de la cuenta vendedora de Mercado Pago (quién cobra y con qué medios), guardados en memoria
 * unos minutos para no consultar la API en cada pago. Un fallo de la API no se guarda: se reintenta
 * en la siguiente consulta.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class MercadoPagoAccount {

    private static final Duration TTL = Duration.ofMinutes(10);

    private final MercadoPagoClient client;
    private final MercadoPagoProperties properties;

    private volatile Cached<AccountInfo> account;
    private volatile Cached<List<PaymentMethodInfo>> methods;

    private record Cached<T>(T value, Instant at) {
        boolean fresh() {
            return at.plus(TTL).isAfter(Instant.now());
        }
    }

    /** Cuenta dueña del access token, o vacío si no hay token o Mercado Pago no respondió. */
    public Optional<AccountInfo> account() {
        if (!properties.isConfigured()) return Optional.empty();
        Cached<AccountInfo> cached = account;
        if (cached != null && cached.fresh()) return Optional.of(cached.value());
        try {
            AccountInfo info = client.getAccount();
            if (info == null) return Optional.empty();
            account = new Cached<>(info, Instant.now());
            return Optional.of(info);
        } catch (PaymentGatewayException | PaymentUnavailableException ex) {
            log.warn("No se pudo consultar la cuenta de Mercado Pago: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    /** Medios de pago activos de la cuenta; lista vacía si no se pudieron consultar. */
    public List<PaymentMethodInfo> paymentMethods() {
        if (!properties.isConfigured()) return List.of();
        Cached<List<PaymentMethodInfo>> cached = methods;
        if (cached != null && cached.fresh()) return cached.value();
        try {
            List<PaymentMethodInfo> active = client.getPaymentMethods().stream()
                    .filter(m -> "active".equals(m.status()))
                    .toList();
            methods = new Cached<>(active, Instant.now());
            return active;
        } catch (PaymentGatewayException | PaymentUnavailableException ex) {
            log.warn("No se pudo consultar los medios de pago de Mercado Pago: {}", ex.getMessage());
            return List.of();
        }
    }

    /** Olvida lo guardado (p. ej. tras cambiar de credenciales); la próxima consulta va a Mercado Pago. */
    public void clearCache() {
        account = null;
        methods = null;
    }

    /**
     * true solo si se confirmó que la cuenta es real. Con una cuenta de prueba no se envía el correo
     * del comprador: Mercado Pago rechaza el checkout si mezcla un usuario real con uno de prueba.
     */
    public boolean isConfirmedLiveAccount() {
        return account().map(a -> !a.isTestUser()).orElse(false);
    }
}
