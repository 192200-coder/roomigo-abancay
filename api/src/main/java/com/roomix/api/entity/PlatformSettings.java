package com.roomix.api.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Configuración de la plataforma que cambia el administrador sin desplegar. Hay una sola fila (id = 1);
 * si falta (p. ej. en las pruebas, que no corren Flyway) se usan los valores por defecto de
 * {@link com.roomix.api.service.impl.PublicationFeeServiceImpl}.
 */
@Entity
@Table(name = "platform_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlatformSettings {

    public static final short SINGLETON_ID = 1;

    @Id
    private Short id;

    /** Precio por publicación en soles. 0 = publicar es gratis. */
    @Column(name = "publication_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal publicationFee;

    /** La primera publicación de cada cuenta no paga la tarifa. */
    @Column(name = "first_publication_free", nullable = false)
    private boolean firstPublicationFree;

    /** El administrador solo puede aprobar publicaciones con la tarifa pagada (o gratis). */
    @Column(name = "approve_requires_payment", nullable = false)
    private boolean approveRequiresPayment;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /** Correo del administrador que hizo el último cambio. */
    @Column(name = "updated_by", length = 100)
    private String updatedBy;
}
