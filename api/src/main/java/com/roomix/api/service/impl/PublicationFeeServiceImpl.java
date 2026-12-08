package com.roomix.api.service.impl;

import com.roomix.api.dto.request.PublicationFeeRequestDto;
import com.roomix.api.dto.response.PublicationFeeQuoteDto;
import com.roomix.api.dto.response.PublicationFeeSettingsDto;
import com.roomix.api.entity.PlatformSettings;
import com.roomix.api.entity.Room;
import com.roomix.api.entity.User;
import com.roomix.api.exception.BadRequestException;
import com.roomix.api.exception.ResourceNotFoundException;
import com.roomix.api.repository.PlatformSettingsRepository;
import com.roomix.api.repository.RoomRepository;
import com.roomix.api.repository.UserRepository;
import com.roomix.api.service.PublicationFeeService;
import com.roomix.api.audit.AdminAudit;
import com.roomix.api.entity.enums.AdminActionType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Service
@RequiredArgsConstructor
@Slf4j
public class PublicationFeeServiceImpl implements PublicationFeeService {

    /** Valores con los que arranca la plataforma (los mismos que siembra V12). */
    static final BigDecimal DEFAULT_FEE = new BigDecimal("3.00");
    static final boolean DEFAULT_FIRST_FREE = true;
    /** En pruebas el administrador aprueba sin exigir el pago (decisión del 5/12/2026). */
    static final boolean DEFAULT_APPROVE_REQUIRES_PAYMENT = false;
    /** Por debajo de esto no se cobra por Mercado Pago: o es 0 (gratis) o al menos S/ 1. */
    static final BigDecimal MINIMUM_CHARGE = new BigDecimal("1.00");

    /** Room.paymentMethod de una publicación que no pagó por ser la primera de la cuenta. */
    public static final String METHOD_FIRST_FREE = "PRIMERA_GRATIS";
    /** Room.paymentMethod de una publicación que no pagó porque el precio era 0. */
    public static final String METHOD_NO_FEE = "SIN_COSTO";

    private static final ZoneId LIMA = ZoneId.of("America/Lima");

    private final PlatformSettingsRepository settingsRepository;
    private final RoomRepository roomRepository;
    private final UserRepository userRepository;
    private final AdminAudit audit;

    private PlatformSettings settings() {
        return settingsRepository.findById(PlatformSettings.SINGLETON_ID)
                .orElseGet(() -> PlatformSettings.builder()
                        .id(PlatformSettings.SINGLETON_ID)
                        .publicationFee(DEFAULT_FEE)
                        .firstPublicationFree(DEFAULT_FIRST_FREE)
                        .approveRequiresPayment(DEFAULT_APPROVE_REQUIRES_PAYMENT)
                        .build());
    }

    @Override
    @Transactional(readOnly = true)
    public PublicationFeeSettingsDto getSettings() {
        return toDto(settings());
    }

    @Override
    @Transactional
    public PublicationFeeSettingsDto updateSettings(PublicationFeeRequestDto request, String adminEmail) {
        BigDecimal fee = request.getPublicationFee().setScale(2, RoundingMode.UNNECESSARY);
        if (fee.signum() > 0 && fee.compareTo(MINIMUM_CHARGE) < 0) {
            throw new BadRequestException("Mercado Pago no cobra montos tan bajos: usa 0 (gratis) o al menos S/ 1.00.");
        }

        PlatformSettings settings = settings();
        settings.setPublicationFee(fee);
        settings.setFirstPublicationFree(request.getFirstPublicationFree());
        settings.setApproveRequiresPayment(request.getApproveRequiresPayment());
        settings.setUpdatedAt(LocalDateTime.now(LIMA));
        settings.setUpdatedBy(adminEmail);
        settingsRepository.save(settings);

        int affected = fee.signum() == 0
                ? roomRepository.waiveUnpaidPublications(BigDecimal.ZERO.setScale(2), METHOD_NO_FEE)
                : roomRepository.repriceUnpaidPublications(fee);
        log.info("Tarifa de publicación cambiada a S/ {} (primera gratis: {}, pago para aprobar: {}) por {}; {} publicaciones sin pagar {}.",
                fee, settings.isFirstPublicationFree(), settings.isApproveRequiresPayment(), adminEmail, affected,
                fee.signum() == 0 ? "quedaron sin costo" : "pasaron al nuevo precio");
        audit.record(adminEmail, AdminActionType.PUBLICATION_FEE_UPDATED, AdminAudit.SETTINGS, null, "Tarifa de publicación",
                "S/ " + fee.toPlainString()
                        + " · primera gratis: " + (settings.isFirstPublicationFree() ? "sí" : "no")
                        + " · exigir pago para aprobar: " + (settings.isApproveRequiresPayment() ? "sí" : "no"));
        return toDto(settings);
    }

    @Override
    @Transactional(readOnly = true)
    public PublicationFeeQuoteDto quoteFor(String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
        PlatformSettings settings = settings();
        boolean free = settings.getPublicationFee().signum() == 0
                || (settings.isFirstPublicationFree() && !user.isFreePublicationUsed());
        return PublicationFeeQuoteDto.builder()
                .publicationFee(settings.getPublicationFee())
                .firstPublicationFree(settings.isFirstPublicationFree())
                .nextPublicationFree(free)
                .nextPublicationAmount(free ? BigDecimal.ZERO.setScale(2) : settings.getPublicationFee())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal currentFee() {
        return settings().getPublicationFee();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean approvalRequiresPayment() {
        return settings().isApproveRequiresPayment();
    }

    @Override
    @Transactional
    public void applyToNewRoom(Room room, User owner) {
        PlatformSettings settings = settings();
        if (settings.getPublicationFee().signum() == 0) {
            // Con todo gratis no se gasta la primera publicación gratis: queda para cuando vuelva a cobrarse.
            waive(room, METHOD_NO_FEE);
        } else if (settings.isFirstPublicationFree() && userRepository.claimFreePublication(owner.getId()) == 1) {
            owner.setFreePublicationUsed(true); // el UPDATE no toca la entidad ya cargada
            waive(room, METHOD_FIRST_FREE);
        } else {
            room.setPublicationFeePaid(false);
            room.setPublicationFeeAmount(settings.getPublicationFee());
            room.setPaymentMethod(null);
            room.setPaymentReference(null);
        }
    }

    private static void waive(Room room, String method) {
        room.setPublicationFeePaid(true);
        room.setPublicationFeeAmount(BigDecimal.ZERO.setScale(2));
        room.setPaymentMethod(method);
        room.setPaymentReference(null);
    }

    private PublicationFeeSettingsDto toDto(PlatformSettings settings) {
        return PublicationFeeSettingsDto.builder()
                .publicationFee(settings.getPublicationFee())
                .firstPublicationFree(settings.isFirstPublicationFree())
                .approveRequiresPayment(settings.isApproveRequiresPayment())
                .minimumCharge(MINIMUM_CHARGE)
                .unpaidPublications(roomRepository.countByPublicationFeePaidFalse())
                .updatedAt(settings.getUpdatedAt())
                .updatedBy(settings.getUpdatedBy())
                .build();
    }
}
