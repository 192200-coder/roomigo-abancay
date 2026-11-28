package com.roomix.api.config;

import com.roomix.api.entity.Role;
import com.roomix.api.entity.User;
import com.roomix.api.entity.enums.UserRole;
import com.roomix.api.entity.enums.UserStatus;
import com.roomix.api.repository.RoleRepository;
import com.roomix.api.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/** Inicializa únicamente infraestructura y la cuenta administrativa configurada por entorno. */
@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;

    @Value("${APP_ADMIN_INITIAL_PASSWORD:}")
    private String initialAdminPassword;

    @Value("${APP_ADMIN_INITIAL_EMAIL:}")
    private String initialAdminEmail;

    @Value("${APP_ADMIN_INITIAL_FIRST_NAME:Administrador}")
    private String initialAdminFirstName;

    @Value("${APP_ADMIN_INITIAL_LAST_NAME:RoomiGo}")
    private String initialAdminLastName;

    @Value("${APP_SUPABASE_RLS_ENABLED:false}")
    private boolean supabaseRlsEnabled;

    @Override
    public void run(String... args) {
        log.info("[SISTEMA] Verificando roles del sistema...");
        Arrays.stream(UserRole.values()).forEach(userRole -> {
            if (roleRepository.findByName(userRole).isEmpty()) {
                roleRepository.save(Role.builder()
                        .name(userRole)
                        .description("Rol predeterminado " + userRole.name())
                        .build());
                log.info("[SISTEMA] Rol garantizado: {}", userRole.name());
            }
        });

        if (initialAdminEmail == null || initialAdminEmail.isBlank()) {
            throw new IllegalStateException("APP_ADMIN_INITIAL_EMAIL es obligatorio para crear el administrador inicial");
        }

        Role adminRole = roleRepository.findByName(UserRole.ROLE_ADMIN).orElseThrow();
        User admin = userRepository.findByEmail(initialAdminEmail).orElse(null);
        if (admin == null && (initialAdminPassword == null || initialAdminPassword.isBlank())) {
            throw new IllegalStateException("APP_ADMIN_INITIAL_PASSWORD es obligatorio para crear el administrador inicial");
        }
        if (admin == null) {
            admin = User.builder().email(initialAdminEmail).build();
        }
        admin.setFirstName(initialAdminFirstName);
        admin.setLastName(initialAdminLastName);
        admin.setRole(adminRole);
        admin.setStatus(UserStatus.ACTIVE);
        if (initialAdminPassword != null && !initialAdminPassword.isBlank()) {
            admin.setPassword(passwordEncoder.encode(initialAdminPassword));
        }
        userRepository.save(admin);
        log.info("[SISTEMA] Usuario administrador inicial garantizado: {}", initialAdminEmail);

        List<String> tables = List.of(
                "users", "roles", "verification_codes", "properties", "rooms",
                "room_images", "amenities", "room_amenities", "reservations",
                "payments", "reviews", "favorites", "notifications", "flyway_schema_history"
        );
        if (!supabaseRlsEnabled) {
            log.info("[SISTEMA] RLS de Supabase omitido; las políticas existentes no se modifican.");
            return;
        }

        log.info("[SEGURIDAD SUPABASE] Habilitando Row Level Security...");
        for (String table : tables) {
            try {
                jdbcTemplate.execute("ALTER TABLE IF EXISTS public." + table + " ENABLE ROW LEVEL SECURITY;");
            } catch (Exception ex) {
                log.warn("[SEGURIDAD SUPABASE] No se pudo habilitar RLS en {}: {}", table, ex.getClass().getSimpleName());
            }
        }
        try {
            jdbcTemplate.execute("""
                    DO $$
                    BEGIN
                        IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'anon') THEN
                            REVOKE ALL ON ALL TABLES IN SCHEMA public FROM anon;
                            REVOKE ALL ON ALL SEQUENCES IN SCHEMA public FROM anon;
                            REVOKE ALL ON ALL ROUTINES IN SCHEMA public FROM anon;
                        END IF;
                        IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'authenticated') THEN
                            REVOKE ALL ON ALL TABLES IN SCHEMA public FROM authenticated;
                            REVOKE ALL ON ALL SEQUENCES IN SCHEMA public FROM authenticated;
                            REVOKE ALL ON ALL ROUTINES IN SCHEMA public FROM authenticated;
                        END IF;
                    END $$;
                    """);
            log.info("[SEGURIDAD SUPABASE] Permisos directos de PostgREST revocados.");
        } catch (Exception ex) {
            log.warn("[SEGURIDAD SUPABASE] No se pudieron revocar permisos públicos: {}", ex.getClass().getSimpleName());
        }
    }
}
