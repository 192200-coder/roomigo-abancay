package com.roomix.api.service;

import com.roomix.api.dto.request.PublicationFeeRequestDto;
import com.roomix.api.dto.response.PublicationFeeQuoteDto;
import com.roomix.api.dto.response.PublicationFeeSettingsDto;
import com.roomix.api.entity.Room;
import com.roomix.api.entity.User;

import java.math.BigDecimal;

/** Tarifa de publicación: precio configurable por el administrador y primera publicación gratis por cuenta. */
public interface PublicationFeeService {

    PublicationFeeSettingsDto getSettings();

    /** Cambia la tarifa. Las publicaciones sin pagar pasan al nuevo precio; con precio 0 quedan cubiertas. */
    PublicationFeeSettingsDto updateSettings(PublicationFeeRequestDto request, String adminEmail);

    /** Lo que pagará el usuario por su próxima publicación. */
    PublicationFeeQuoteDto quoteFor(String userEmail);

    /** Precio vigente por publicación. */
    BigDecimal currentFee();

    /** El administrador solo puede aprobar publicaciones con la tarifa cubierta. */
    boolean approvalRequiresPayment();

    /**
     * Fija la tarifa de una publicación nueva: gratis si el precio es 0 o si es la primera de la cuenta
     * (y eso la gasta); si no, queda pendiente de pago con el precio vigente. Debe llamarse en una transacción.
     */
    void applyToNewRoom(Room room, User owner);
}
