package com.roomix.api;

import tools.jackson.databind.ObjectMapper;
import com.roomix.api.dto.common.RoomPhotoDto;
import com.roomix.api.dto.request.RoomRequestDto;
import com.roomix.api.entity.*;
import com.roomix.api.entity.enums.*;
import com.roomix.api.payment.MercadoPagoClient;
import com.roomix.api.payment.MercadoPagoModels.PaymentInfo;
import com.roomix.api.payment.MercadoPagoModels.PreferenceResponse;
import com.roomix.api.repository.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tarifa de publicación: primera publicación gratis por cuenta, precio que cambia el administrador y
 * cobros de Mercado Pago que llegan cuando la publicación ya no tenía costo.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:roomix-publication-fee;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class PublicationFeeIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PropertyRepository propertyRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private PaymentRefundRepository refundRepository;
    @Autowired private PlatformSettingsRepository settingsRepository;

    @MockitoBean private MercadoPagoClient mercadoPago;

    private User owner;
    private Property property;

    @BeforeEach
    void setUp() {
        owner = saveOwner(false);
        property = propertyRepository.save(Property.builder()
                .owner(owner).title("Casa").address("Jr. Lima 100").city("Abancay").build());
        when(mercadoPago.createPreference(any(), anyString()))
                .thenReturn(new PreferenceResponse("pref-1", "https://mp.test/checkout/1", null));
    }

    @AfterEach
    void restoreDefaultFee() {
        settingsRepository.deleteAll(); // sin fila se usan los valores por defecto (S/ 3, primera gratis)
    }

    @Test
    void firstPublicationIsFreeAndTheNextOnesPayTheCurrentFee() throws Exception {
        mockMvc.perform(get("/api/v1/payments/publication-fee").with(asOwner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.publicationFee").value(3.0))
                .andExpect(jsonPath("$.data.nextPublicationFree").value(true))
                .andExpect(jsonPath("$.data.nextPublicationAmount").value(0.0));

        long first = createRoom();
        Room free = roomRepository.findById(first).orElseThrow();
        assertThat(free.isPublicationFeePaid()).isTrue();
        assertThat(free.getPublicationFeeAmount()).isEqualByComparingTo("0");
        assertThat(free.getPaymentMethod()).isEqualTo("PRIMERA_GRATIS");
        assertThat(userRepository.findById(owner.getId()).orElseThrow().isFreePublicationUsed()).isTrue();

        mockMvc.perform(post("/api/v1/payments/checkout/rooms/" + first + "/publication").with(asOwner()))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/v1/payments/publication-fee").with(asOwner()))
                .andExpect(jsonPath("$.data.nextPublicationFree").value(false))
                .andExpect(jsonPath("$.data.nextPublicationAmount").value(3.0));

        long second = createRoom();
        Room paid = roomRepository.findById(second).orElseThrow();
        assertThat(paid.isPublicationFeePaid()).isFalse();
        assertThat(paid.getPublicationFeeAmount()).isEqualByComparingTo("3.00");
        mockMvc.perform(post("/api/v1/payments/checkout/rooms/" + second + "/publication").with(asOwner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.amount").value(3.0));

        // Borrar la publicación gratis no devuelve el beneficio
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/v1/rooms/" + first).with(asOwner()))
                .andExpect(status().is2xxSuccessful());
        long third = createRoom();
        assertThat(roomRepository.findById(third).orElseThrow().isPublicationFeePaid()).isFalse();
    }

    @Test
    void adminChangesTheFeeAndUnpaidPublicationsFollowIt() throws Exception {
        markFreePublicationUsed();
        Room unpaid = saveUnpaidRoom();

        mockMvc.perform(put("/api/v1/admin/payments/publication-fee").with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"publicationFee\": 1, \"firstPublicationFree\": false, \"approveRequiresPayment\": false}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/admin/payments/publication-fee").with(asAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"publicationFee\": 5.5, \"firstPublicationFree\": false, \"approveRequiresPayment\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.publicationFee").value(5.5))
                .andExpect(jsonPath("$.data.firstPublicationFree").value(false))
                .andExpect(jsonPath("$.data.updatedBy").value("admin@roomix.test"));

        assertThat(roomRepository.findById(unpaid.getId()).orElseThrow().getPublicationFeeAmount()).isEqualByComparingTo("5.50");

        // Sin primera gratis, una cuenta nueva también paga
        User newcomer = saveOwner(false);
        mockMvc.perform(get("/api/v1/payments/publication-fee").with(user(newcomer.getEmail()).roles("OWNER")))
                .andExpect(jsonPath("$.data.nextPublicationFree").value(false))
                .andExpect(jsonPath("$.data.nextPublicationAmount").value(5.5));

        mockMvc.perform(get("/api/v1/admin/payments/publication-fee").with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.publicationFee").value(5.5))
                .andExpect(jsonPath("$.data.minimumCharge").value(1.0));
    }

    @Test
    void adminApprovesUnpaidPublicationsUnlessPaymentIsRequired() throws Exception {
        markFreePublicationUsed();
        Room unpaid = saveUnpaidRoom();

        // Mientras RoomiGo está en pruebas (valor por defecto) se aprueba sin exigir el pago
        mockMvc.perform(get("/api/v1/admin/payments/publication-fee").with(asAdmin()))
                .andExpect(jsonPath("$.data.approveRequiresPayment").value(false));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/api/v1/admin/rooms/" + unpaid.getId() + "/approve").with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.data.publicationFeePaid").value(false));

        Room other = saveUnpaidRoom();
        mockMvc.perform(put("/api/v1/admin/payments/publication-fee").with(asAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"publicationFee\": 3, \"firstPublicationFree\": true, \"approveRequiresPayment\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.approveRequiresPayment").value(true));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/api/v1/admin/rooms/" + other.getId() + "/approve").with(asAdmin()))
                .andExpect(status().isConflict());
    }

    @Test
    void feeMustBeZeroOrACollectableAmount() throws Exception {
        for (String fee : List.of("0.5", "-1", "3.555", "501", "null")) {
            mockMvc.perform(put("/api/v1/admin/payments/publication-fee").with(asAdmin())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"publicationFee\": " + fee + ", \"firstPublicationFree\": true, \"approveRequiresPayment\": false}"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void zeroFeeMakesEveryPublicationFreeWithoutSpendingTheFirstOne() throws Exception {
        markFreePublicationUsed();
        Room unpaid = saveUnpaidRoom();

        setFee("0", true);

        Room waived = roomRepository.findById(unpaid.getId()).orElseThrow();
        assertThat(waived.isPublicationFeePaid()).isTrue();
        assertThat(waived.getPaymentMethod()).isEqualTo("SIN_COSTO");

        User newcomer = saveOwner(false);
        Property other = propertyRepository.save(Property.builder()
                .owner(newcomer).title("Otra casa").address("Av. Arenas 200").city("Abancay").build());
        long created = createRoom(other, newcomer.getEmail());
        assertThat(roomRepository.findById(created).orElseThrow().getPaymentMethod()).isEqualTo("SIN_COSTO");
        assertThat(userRepository.findById(newcomer.getId()).orElseThrow().isFreePublicationUsed()).isFalse();
    }

    @Test
    void chargeForAPublicationThatBecameFreeIsMarkedForRefund() throws Exception {
        markFreePublicationUsed();
        Room unpaid = saveUnpaidRoom();
        mockMvc.perform(post("/api/v1/payments/checkout/rooms/" + unpaid.getId() + "/publication").with(asOwner()))
                .andExpect(status().isOk());

        setFee("0", true); // mientras el propietario estaba en Mercado Pago

        when(mercadoPago.getPayment("9001")).thenReturn(new PaymentInfo(9001L, "approved", "accredited",
                "PUBLICATION-" + unpaid.getId(), new BigDecimal("3.00"), "PEN", "yape", "digital_wallet",
                OffsetDateTime.now(), false));
        mockMvc.perform(get("/api/v1/payments/mercadopago/confirm").param("paymentId", "9001").with(asOwner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("FAILED"))
                .andExpect(jsonPath("$.data.statusDetail").value("publicacion_sin_costo"));

        assertThat(refundRepository.findByProviderPaymentId("9001")).hasValueSatisfying(refund ->
                assertThat(refund.getReason()).isEqualTo("publicacion_sin_costo"));
        assertThat(roomRepository.findById(unpaid.getId()).orElseThrow().getPaymentMethod()).isEqualTo("SIN_COSTO");
    }

    // ------------------------------------------------------------------- helpers

    private long createRoom() throws Exception {
        return createRoom(property, owner.getEmail());
    }

    private long createRoom(Property target, String ownerEmail) throws Exception {
        RoomRequestDto request = RoomRequestDto.builder()
                .propertyId(target.getId())
                .title("Cuarto cerca a la UNAMBA")
                .description("Cuarto amplio con escritorio")
                .pricePerMonth(new BigDecimal("400.00"))
                .depositPrice(new BigDecimal("200.00"))
                .roomType(RoomType.ROOM)
                .capacity(1)
                .photos(List.of(
                        new RoomPhotoDto("https://fotos.test/fachada.jpg", PhotoCategory.FACADE),
                        new RoomPhotoDto("https://fotos.test/cuarto.jpg", PhotoCategory.ROOM),
                        new RoomPhotoDto("https://fotos.test/bano.jpg", PhotoCategory.BATHROOM)))
                .build();
        String body = mockMvc.perform(post("/api/v1/rooms").with(user(ownerEmail).roles("OWNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).path("data").path("id").asLong();
    }

    private void setFee(String fee, boolean firstFree) throws Exception {
        mockMvc.perform(put("/api/v1/admin/payments/publication-fee").with(asAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"publicationFee\": " + fee + ", \"firstPublicationFree\": " + firstFree + ", \"approveRequiresPayment\": false}"))
                .andExpect(status().isOk());
    }

    private Room saveUnpaidRoom() {
        return roomRepository.save(Room.builder()
                .property(property).title("Cuarto sin pagar")
                .pricePerMonth(new BigDecimal("400.00")).roomType(RoomType.ROOM)
                .status(RoomStatus.PENDING_APPROVAL)
                .publicationFeePaid(false).publicationFeeAmount(new BigDecimal("3.00"))
                .build());
    }

    private void markFreePublicationUsed() {
        owner.setFreePublicationUsed(true);
        owner = userRepository.save(owner);
    }

    private User saveOwner(boolean freeUsed) {
        return userRepository.save(User.builder()
                .firstName("Test").lastName("Owner").email("owner-" + UUID.randomUUID() + "@roomix.test").password("x")
                .freePublicationUsed(freeUsed)
                .role(roleRepository.findByName(UserRole.ROLE_OWNER).orElseThrow()).build());
    }

    private RequestPostProcessor asOwner() {
        return user(owner.getEmail()).roles("OWNER");
    }

    private static RequestPostProcessor asAdmin() {
        return user("admin@roomix.test").roles("ADMIN");
    }
}
