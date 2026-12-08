package com.roomix.api;

import com.roomix.api.entity.*;
import com.roomix.api.entity.enums.*;
import com.roomix.api.payment.MercadoPagoClient;
import com.roomix.api.payment.MercadoPagoModels.PaymentInfo;
import com.roomix.api.payment.MercadoPagoModels.PreferenceResponse;
import com.roomix.api.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Dar de baja una publicación: eliminarla conserva sus pagos en el historial (V13) y ocultarla la saca de la
 * vista pública sin perderla.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:roomix-room-removal;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class RoomRemovalIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PropertyRepository propertyRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private ReservationRepository reservationRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private PaymentRefundRepository refundRepository;
    @Autowired private FavoriteRepository favoriteRepository;

    @MockitoBean private MercadoPagoClient mercadoPago;

    private User owner;
    private User tenant;
    private Room room;

    @BeforeEach
    void setUp() {
        owner = saveUser(UserRole.ROLE_OWNER);
        tenant = saveUser(UserRole.ROLE_TENANT);
        Property property = propertyRepository.save(Property.builder()
                .owner(owner).title("Casa").address("Jr. Lima 100").city("Abancay").build());
        room = roomRepository.save(Room.builder()
                .property(property).title("El cuarto de mi casa")
                .pricePerMonth(new BigDecimal("400.00")).depositPrice(new BigDecimal("200.00"))
                .roomType(RoomType.ROOM).status(RoomStatus.AVAILABLE)
                .publicationFeePaid(false).publicationFeeAmount(new BigDecimal("3.00"))
                .build());
        when(mercadoPago.createPreference(any(), anyString()))
                .thenReturn(new PreferenceResponse("pref-1", "https://mp.test/checkout/1", null));
    }

    @Test
    void deletingAPaidPublicationKeepsItsPaymentsAndRemovesFavorites() throws Exception {
        Payment publication = paymentRepository.save(Payment.builder()
                .purpose(PaymentPurpose.ROOM_PUBLICATION).room(room)
                .externalReference("PUBLICATION-" + room.getId()).amount(new BigDecimal("3.00"))
                .paymentMethod("yape").providerPaymentId("pub-" + room.getId()).status(PaymentStatus.COMPLETED)
                .build());
        Reservation past = reservationRepository.save(Reservation.builder()
                .room(room).tenant(tenant).status(ReservationStatus.COMPLETED).months(1)
                .startDate(LocalDate.now().minusMonths(3)).endDate(LocalDate.now().minusMonths(2))
                .totalPrice(new BigDecimal("400.00")).initialPayment(new BigDecimal("600.00"))
                .build());
        Payment booking = paymentRepository.save(Payment.builder()
                .purpose(PaymentPurpose.BOOKING).reservation(past)
                .externalReference("BOOKING-" + past.getId()).amount(new BigDecimal("600.00"))
                .paymentMethod("visa").providerPaymentId("book-" + past.getId()).status(PaymentStatus.COMPLETED)
                .build());
        favoriteRepository.save(Favorite.builder().user(tenant).room(room).build());

        mockMvc.perform(delete("/api/v1/rooms/" + room.getId()).with(as(owner)))
                .andExpect(status().is2xxSuccessful());

        assertThat(roomRepository.findById(room.getId())).isEmpty();
        assertThat(reservationRepository.findById(past.getId())).isEmpty();
        assertThat(favoriteRepository.existsByUserIdAndRoomId(tenant.getId(), room.getId())).isFalse();
        assertThat(paymentRepository.findById(publication.getId())).hasValueSatisfying(p -> {
            assertThat(p.getRoom()).isNull();
            assertThat(p.getTargetTitle()).isEqualTo("El cuarto de mi casa");
            assertThat(p.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        });
        assertThat(paymentRepository.findById(booking.getId())).hasValueSatisfying(p -> {
            assertThat(p.getReservation()).isNull();
            assertThat(p.getTargetTitle()).isEqualTo("El cuarto de mi casa");
        });
    }

    @Test
    void theAdminCanDeleteItToo() throws Exception {
        favoriteRepository.save(Favorite.builder().user(tenant).room(room).build());
        mockMvc.perform(delete("/api/v1/admin/rooms/" + room.getId()).with(asAdmin()))
                .andExpect(status().is2xxSuccessful());
        assertThat(roomRepository.findById(room.getId())).isEmpty();
    }

    @Test
    void aCurrentConfirmedReservationBlocksTheDeletion() throws Exception {
        reservationRepository.save(Reservation.builder()
                .room(room).tenant(tenant).status(ReservationStatus.CONFIRMED).months(2)
                .startDate(LocalDate.now().minusDays(10)).endDate(LocalDate.now().plusMonths(2))
                .totalPrice(new BigDecimal("800.00")).initialPayment(new BigDecimal("600.00"))
                .build());

        mockMvc.perform(delete("/api/v1/rooms/" + room.getId()).with(as(owner)))
                .andExpect(status().isConflict());
        assertThat(roomRepository.findById(room.getId())).isPresent();
    }

    @Test
    void aHiddenPublicationIsNotPublicButItsOwnerAndTheAdminStillSeeIt() throws Exception {
        mockMvc.perform(patch("/api/v1/rooms/" + room.getId() + "/status").param("status", "MAINTENANCE").with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("MAINTENANCE"));

        mockMvc.perform(get("/api/v1/rooms/" + room.getId())).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/rooms/" + room.getId() + "/manage").with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(room.getId()));
        mockMvc.perform(get("/api/v1/rooms/" + room.getId() + "/manage").with(asAdmin()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/rooms/" + room.getId() + "/manage").with(as(tenant)))
                .andExpect(status().is4xxClientError());
        mockMvc.perform(get("/api/v1/rooms/" + room.getId() + "/manage"))
                .andExpect(status().isForbidden()); // anónimo: AccessDenied del @PreAuthorize

        mockMvc.perform(patch("/api/v1/rooms/" + room.getId() + "/status").param("status", "AVAILABLE").with(as(owner)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/rooms/" + room.getId())).andExpect(status().isOk());
    }

    @Test
    void aChargeForADeletedPublicationIsMarkedForRefund() throws Exception {
        mockMvc.perform(post("/api/v1/payments/checkout/rooms/" + room.getId() + "/publication").with(as(owner)))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/v1/rooms/" + room.getId()).with(as(owner)))
                .andExpect(status().is2xxSuccessful());

        when(mercadoPago.getPayment("9101")).thenReturn(new PaymentInfo(9101L, "approved", "accredited",
                "PUBLICATION-" + room.getId(), new BigDecimal("3.00"), "PEN", "yape", "digital_wallet",
                OffsetDateTime.now(), false));
        mockMvc.perform(get("/api/v1/payments/mercadopago/confirm").param("paymentId", "9101").with(as(owner)))
                .andExpect(status().isConflict());

        assertThat(refundRepository.findByProviderPaymentId("9101")).hasValueSatisfying(refund ->
                assertThat(refund.getReason()).isEqualTo("publicacion_eliminada"));
        assertThat(paymentRepository.findByExternalReference("PUBLICATION-" + room.getId())).hasValueSatisfying(p -> {
            assertThat(p.getStatus()).isEqualTo(PaymentStatus.FAILED);
            assertThat(p.getStatusDetail()).isEqualTo("publicacion_eliminada");
        });

        // El cobro por devolver aparece en la Pasarela de pagos con el título de la publicación borrada
        mockMvc.perform(get("/api/v1/admin/payments/gateway").with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.needsRefund[0].concept").value("Publicación eliminada: El cuarto de mi casa"));
    }

    // ------------------------------------------------------------------- helpers

    private User saveUser(UserRole role) {
        return userRepository.save(User.builder()
                .firstName("Test").lastName(role.name()).email(UUID.randomUUID() + "@roomix.test").password("x")
                .role(roleRepository.findByName(role).orElseThrow()).build());
    }

    private static RequestPostProcessor as(User user) {
        String role = user.getRole().getName().name().replace("ROLE_", "");
        return user(user.getEmail()).roles(role);
    }

    /** El administrador que crea DataInitializer (APP_ADMIN_INITIAL_EMAIL de las pruebas). */
    private static RequestPostProcessor asAdmin() {
        return user("admin@roomix.com").roles("ADMIN");
    }
}
