package com.roomix.api.security.google;

import java.time.Instant;

/**
 * Datos de la persona sacados de un ID token de Google ya verificado.
 *
 * @param issuedAt cuándo emitió Google el token (claim iat): sirve para exigir una confirmación reciente.
 */
public record GoogleIdentity(
        String subject,
        String email,
        boolean emailVerified,
        String givenName,
        String familyName,
        String picture,
        Instant issuedAt) {

    /** Sin fecha de emisión: alcanza para iniciar sesión, no para confirmar cambios de la cuenta. */
    public GoogleIdentity(String subject, String email, boolean emailVerified, String givenName,
                          String familyName, String picture) {
        this(subject, email, emailVerified, givenName, familyName, picture, null);
    }
}
