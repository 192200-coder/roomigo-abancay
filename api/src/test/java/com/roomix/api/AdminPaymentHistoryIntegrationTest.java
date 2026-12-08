package com.roomix.api;

import com.roomix.api.entity.*;
import com.roomix.api.entity.enums.*;
import com.roomix.api.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Historial de cobros del administrador y reembolsos marcados a mano como devueltos. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:roomix-admin-payments;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class AdminPaymentHistoryIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PropertyRepository propertyRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private ReservationRepository reservationRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private PaymentRefundRepository refundRepository;
    @Autowired private AdminActionRepository actionRepository;

    private User owner;
    private User tenant;
    private Room room;

    @BeforeEach
    void setUp() {
        owner = saveUser(UserRole.ROLE_OWNER, "Elena");
        tenant = saveUser(UserRole.ROLE_TENANT, "Mario");
        Property property = propertyRepository.save(Property.builder()
                .owner(owner).title("Casa").address("Jr. Lima 100").city("Abancay").build());
        room = roomRepository.save(Room.builder()
                .property(property).title("Cuarto con cobros")
                .pricePerMonth(new BigDecimal("400.00")).roomType(RoomType.ROOM).status(RoomStatus.AVAILABLE)
                .publicationFeePaid(true).publicationFeeAmount(new BigDecimal("3.00"))
                .build());
    }

    @Test
    void historyShowsWhoPaysEachConceptAndItsRefunds() throws Exception {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Payment publication = paymentRepository.save(Payment.builder()
                .purpose(PaymentPurpose.ROOM_PUBLICATION).room(room)
                .externalReference("PUBLICATION-" + tag).amount(new BigDecimal("3.00"))
                .paymentMethod("yape").providerPaymentId("pub-" + tag).status(PaymentStatus.COMPLETED)
                .paidAt(LocalDateTime.now()).build());
        refundRepository.save(PaymentRefund.builder()
                .payment(publication).providerPaymentId("dup-" + tag).amount(new BigDecimal("3.00")).currency("PEN")
                .reason(PaymentRefund.REASON_DUPLICATE).chargedAt(LocalDateTime.now()).build());
        Reservation stay = reservationRepository.save(Reservation.builder()
                .room(room).tenant(tenant).status(ReservationStatus.CONFIRMED).months(1)
                .startDate(LocalDate.now().plusDays(3)).endDate(LocalDate.now().plusMonths(1))
                .totalPrice(new BigDecimal("400.00")).initialPayment(new BigDecimal("600.00"))
                .build());
        paymentRepository.save(Payment.builder()
                .purpose(PaymentPurpose.BOOKING).reservation(stay)
                .externalReference("BOOKING-" + tag).amount(new BigDecimal("600.00"))
                .paymentMethod("MERCADO_PAGO").status(PaymentStatus.PENDING).build());
        paymentRepository.save(Payment.builder()
                .purpose(PaymentPurpose.ROOM_PUBLICATION).targetTitle("Cuarto que ya no está")
                .externalReference("PUBLICATION-old-" + tag).amount(new BigDecimal("3.00"))
                .paymentMethod("visa").providerPaymentId("old-" + tag).status(PaymentStatus.COMPLETED).build());

        mockMvc.perform(get("/api/v1/admin/payments/history").with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.providerPaymentId == 'pub-" + tag + "')].concept").value("Publicación: Cuarto con cobros"))
                .andExpect(jsonPath("$.data[?(@.providerPaymentId == 'pub-" + tag + "')].payerName").value("Elena Prueba"))
                .andExpect(jsonPath("$.data[?(@.providerPaymentId == 'pub-" + tag + "')].payerEmail").value(owner.getEmail()))
                .andExpect(jsonPath("$.data[?(@.providerPaymentId == 'pub-" + tag + "')].refunds[0].providerPaymentId").value("dup-" + tag))
                .andExpect(jsonPath("$.data[?(@.providerPaymentId == 'pub-" + tag + "')].refunds[0].reason").value("cobro_duplicado"))
                .andExpect(jsonPath("$.data[?(@.reservationId == " + stay.getId() + ")].payerName").value("Mario Prueba"))
                .andExpect(jsonPath("$.data[?(@.reservationId == " + stay.getId() + ")].status").value("PENDING"))
                .andExpect(jsonPath("$.data[?(@.providerPaymentId == 'old-" + tag + "')].concept").value("Publicación eliminada: Cuarto que ya no está"))
                .andExpect(jsonPath("$.data[?(@.providerPaymentId == 'old-" + tag + "')].payerEmail").value(contains(nullValue())));
    }

    @Test
    void markingARefundAsReturnedTakesItOffThePendingListOnce() throws Exception {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Payment publication = paymentRepository.save(Payment.builder()
                .purpose(PaymentPurpose.ROOM_PUBLICATION).room(room)
                .externalReference("PUBLICATION-" + tag).amount(new BigDecimal("3.00"))
                .paymentMethod("yape").providerPaymentId("pub-" + tag).status(PaymentStatus.COMPLETED).build());
        refundRepository.save(PaymentRefund.builder()
                .payment(publication).providerPaymentId("9001" + tag.hashCode()).amount(new BigDecimal("3.00")).currency("PEN")
                .reason(PaymentRefund.REASON_DUPLICATE).chargedAt(LocalDateTime.now()).build());
        String refundId = "9001" + tag.hashCode();

        mockMvc.perform(post("/api/v1/admin/payments/refunds/" + refundId + "/returned").with(as(owner)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/admin/payments/refunds/" + refundId + "/returned").with(asAdmin()))
                .andExpect(status().isOk());

        assertThat(refundRepository.findByProviderPaymentId(refundId).orElseThrow().getRefundedAt()).isNotNull();
        assertThat(refundRepository.findByRefundedAtIsNullOrderByCreatedAtDesc())
                .noneMatch(r -> r.getProviderPaymentId().equals(refundId));
        mockMvc.perform(post("/api/v1/admin/payments/refunds/" + refundId + "/returned").with(asAdmin()))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/v1/admin/payments/refunds/no-existe/returned").with(asAdmin()))
                .andExpect(status().isNotFound());

        assertThat(actionRepository.findAll()).anySatisfy(a -> {
            assertThat(a.getAction()).isEqualTo(AdminActionType.REFUND_MARKED);
            assertThat(a.getTargetId()).isEqualTo(publication.getId());
            assertThat(a.getTargetLabel()).isEqualTo("Publicación: Cuarto con cobros");
            assertThat(a.getDetail()).isEqualTo("N.° " + refundId + " · PEN 3.00 · cobro_duplicado");
        });
    }

    // ------------------------------------------------------------------- helpers

    private User saveUser(UserRole role, String firstName) {
        return userRepository.save(User.builder()
                .firstName(firstName).lastName("Prueba").email(UUID.randomUUID() + "@roomix.test").password("x")
                .role(roleRepository.findByName(role).orElseThrow()).build());
    }

    private static RequestPostProcessor as(User user) {
        return user(user.getEmail()).roles(user.getRole().getName().name().replace("ROLE_", ""));
    }

    private static RequestPostProcessor asAdmin() {
        return user("admin@roomix.com").roles("ADMIN");
    }
}
