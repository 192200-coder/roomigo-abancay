package com.roomix.api;

import tools.jackson.databind.ObjectMapper;
import com.roomix.api.entity.*;
import com.roomix.api.entity.enums.*;
import com.roomix.api.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Gestión de cuentas desde el panel de administración y bitácora de acciones (V14). */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:roomix-admin-users;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class AdminUserManagementIntegrationTest {

    private static final String PASSWORD = "Clave#2026";
    private static final String ADMIN = "admin@roomix.com";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PropertyRepository propertyRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private AdminActionRepository actionRepository;

    private User owner;
    private Property property;

    @BeforeEach
    void setUp() {
        owner = saveUser(UserRole.ROLE_OWNER);
        property = propertyRepository.save(Property.builder()
                .owner(owner).title("Casa").address("Jr. Lima 100").city("Abancay").build());
    }

    @Test
    void suspendingHidesTheOwnersRoomsAndClosesSessionsAndReactivatingRestoresThem() throws Exception {
        Room visible = saveRoom("Cuarto visible", RoomStatus.AVAILABLE);
        Room ownHidden = saveRoom("Cuarto que él ocultó", RoomStatus.MAINTENANCE);
        String token = login(owner.getEmail());
        mockMvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + token)).andExpect(status().isOk());

        mockMvc.perform(withIp(patch("/api/v1/admin/users/" + owner.getId() + "/status")).with(asAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SUSPENDED\",\"reason\":\"Fotos que no son del inmueble\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUSPENDED"))
                .andExpect(jsonPath("$.data.suspensionReason").value("Fotos que no son del inmueble"))
                .andExpect(jsonPath("$.data.publicationCount").value(2));

        assertThat(roomRepository.findById(visible.getId())).hasValueSatisfying(r -> {
            assertThat(r.getStatus()).isEqualTo(RoomStatus.MAINTENANCE);
            assertThat(r.isHiddenBySuspension()).isTrue();
        });
        assertThat(roomRepository.findById(ownHidden.getId()).orElseThrow().isHiddenBySuspension()).isFalse();
        mockMvc.perform(get("/api/v1/rooms/" + visible.getId())).andExpect(status().isNotFound());

        // La sesión abierta deja de valer y no puede volver a entrar
        mockMvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(withIp(post("/api/v1/auth/login")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + owner.getEmail() + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Tu cuenta está inactiva o suspendida. Escríbenos para revisarla."));

        mockMvc.perform(withIp(patch("/api/v1/admin/users/" + owner.getId() + "/status")).with(asAdmin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.suspensionReason").doesNotExist());

        assertThat(roomRepository.findById(visible.getId())).hasValueSatisfying(r -> {
            assertThat(r.getStatus()).isEqualTo(RoomStatus.AVAILABLE);
            assertThat(r.isHiddenBySuspension()).isFalse();
        });
        assertThat(roomRepository.findById(ownHidden.getId()).orElseThrow().getStatus()).isEqualTo(RoomStatus.MAINTENANCE);
        assertThat(login(owner.getEmail())).isNotBlank();

        mockMvc.perform(get("/api/v1/admin/activity").with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].action").value("USER_REACTIVATED"))
                .andExpect(jsonPath("$.data[0].detail").value("1 publicación volvió a publicarse"))
                .andExpect(jsonPath("$.data[1].action").value("USER_SUSPENDED"))
                .andExpect(jsonPath("$.data[1].detail").value("Fotos que no son del inmueble · 1 publicación oculta"))
                .andExpect(jsonPath("$.data[1].adminEmail").value(ADMIN));
    }

    @Test
    void theAdminChangesRolesBetweenTenantAndOwnerOnly() throws Exception {
        User tenant = saveUser(UserRole.ROLE_TENANT);
        mockMvc.perform(withIp(patch("/api/v1/admin/users/" + tenant.getId() + "/role")).with(asAdmin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ROLE_OWNER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("ROLE_OWNER"));
        assertThat(actionRepository.findAll()).anySatisfy(a -> {
            assertThat(a.getAction()).isEqualTo(AdminActionType.USER_ROLE_CHANGED);
            assertThat(a.getTargetId()).isEqualTo(tenant.getId());
            assertThat(a.getDetail()).isEqualTo("Inquilino → Propietario");
        });

        mockMvc.perform(withIp(patch("/api/v1/admin/users/" + tenant.getId() + "/role")).with(asAdmin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ROLE_ADMIN\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void ownAccountAndOtherAdminsAreOffLimits() throws Exception {
        User admin = userRepository.findByEmail(ADMIN).orElseThrow();
        mockMvc.perform(withIp(patch("/api/v1/admin/users/" + admin.getId() + "/status")).with(asAdmin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SUSPENDED\"}"))
                .andExpect(status().isConflict());

        User otherAdmin = saveUser(UserRole.ROLE_ADMIN);
        mockMvc.perform(withIp(patch("/api/v1/admin/users/" + otherAdmin.getId() + "/role")).with(asAdmin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ROLE_TENANT\"}"))
                .andExpect(status().isConflict());

        // Un propietario no llega a estos endpoints
        mockMvc.perform(withIp(patch("/api/v1/admin/users/" + otherAdmin.getId() + "/status"))
                        .with(user(owner.getEmail()).roles("OWNER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SUSPENDED\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void usersListCountsPublicationsAndModerationIsLogged() throws Exception {
        Room pending = saveRoom("Cuarto por revisar", RoomStatus.PENDING_APPROVAL);
        saveRoom("Otro cuarto", RoomStatus.AVAILABLE);

        String list = mockMvc.perform(get("/api/v1/admin/users").with(asAdmin()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(objectMapper.readTree(list).path("data").valueStream()
                .filter(u -> u.path("id").asLong() == owner.getId())
                .findFirst().orElseThrow().path("publicationCount").asLong()).isEqualTo(2);

        mockMvc.perform(get("/api/v1/admin/users/" + owner.getId() + "/rooms").with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        mockMvc.perform(withIp(patch("/api/v1/admin/rooms/" + pending.getId() + "/approve")).with(asAdmin()))
                .andExpect(status().isOk());
        mockMvc.perform(withIp(patch("/api/v1/rooms/" + pending.getId() + "/status")).param("status", "MAINTENANCE").with(asAdmin()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/admin/activity").param("limit", "2").with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].action").value("ROOM_STATUS_CHANGED"))
                .andExpect(jsonPath("$.data[0].detail").value("Disponible → Oculta"))
                .andExpect(jsonPath("$.data[0].targetLabel").value("Cuarto por revisar"))
                .andExpect(jsonPath("$.data[1].action").value("ROOM_APPROVED"));

        // Lo que el propietario hace con lo suyo no entra en la bitácora
        long before = actionRepository.count();
        mockMvc.perform(withIp(patch("/api/v1/rooms/" + pending.getId() + "/status")).param("status", "AVAILABLE")
                        .with(user(owner.getEmail()).roles("OWNER")))
                .andExpect(status().isOk());
        assertThat(actionRepository.count()).isEqualTo(before);
    }

    // ------------------------------------------------------------------- helpers

    private Room saveRoom(String title, RoomStatus status) {
        return roomRepository.save(Room.builder()
                .property(property).title(title)
                .pricePerMonth(new BigDecimal("400.00")).roomType(RoomType.ROOM).status(status)
                .publicationFeePaid(true).publicationFeeAmount(BigDecimal.ZERO)
                .build());
    }

    private User saveUser(UserRole role) {
        return userRepository.save(User.builder()
                .firstName("Ana").lastName(role.name()).email(UUID.randomUUID() + "@roomix.test")
                .password(passwordEncoder.encode(PASSWORD))
                .role(roleRepository.findByName(role).orElseThrow()).build());
    }

    private String login(String email) throws Exception {
        String body = mockMvc.perform(withIp(post("/api/v1/auth/login")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).path("data").path("accessToken").asText();
    }

    /** IP distinta por petición: el límite de peticiones no debe frenar la prueba. */
    private static MockHttpServletRequestBuilder withIp(MockHttpServletRequestBuilder request) {
        return request.header("X-Forwarded-For", "10.7." + ThreadLocalRandom.current().nextInt(256) + "."
                + ThreadLocalRandom.current().nextInt(256));
    }

    private static RequestPostProcessor asAdmin() {
        return user(ADMIN).roles("ADMIN");
    }
}
