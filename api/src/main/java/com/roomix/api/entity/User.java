package com.roomix.api.entity;

import com.roomix.api.entity.enums.UserStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "first_name", nullable = false, length = 50)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 50)
    private String lastName;

    @Column(nullable = false, unique = true, length = 100)
    private String email;

    @Column(nullable = false, length = 255)
    private String password;

    @Column(length = 20)
    private String phone;

    /** Foto comprimida en base64 (data URL) o una URL https. */
    @Column(name = "profile_image", columnDefinition = "TEXT")
    private String profileImage;

    /** Los tokens emitidos antes de este momento dejan de valer (cambio o recuperación de contraseña). */
    @Column(name = "password_changed_at")
    private LocalDateTime passwordChangedAt;

    /**
     * Ya usó su primera publicación gratis. Se marca al crearla y no se devuelve si la borra: borrar y volver a
     * publicar no da otra gratis.
     */
    @Column(name = "free_publication_used", nullable = false)
    @Builder.Default
    private boolean freePublicationUsed = false;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "role_id", nullable = false)
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    @Builder.Default
    private UserStatus status = UserStatus.ACTIVE;

    /** Motivo que anotó el administrador al suspender la cuenta (V14). Solo lo ve el administrador. */
    @Column(name = "suspension_reason", length = 300)
    private String suspensionReason;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
