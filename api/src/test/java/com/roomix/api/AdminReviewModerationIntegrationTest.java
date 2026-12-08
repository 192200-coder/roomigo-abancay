package com.roomix.api;

import com.roomix.api.entity.*;
import com.roomix.api.entity.enums.*;
import com.roomix.api.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Moderación de opiniones: el administrador retira una opinión y la ficha deja de mostrarla y de contarla. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:roomix-review-moderation;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class AdminReviewModerationIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PropertyRepository propertyRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private ReservationRepository reservationRepository;
    @Autowired private ReviewRepository reviewRepository;
    @Autowired private AdminActionRepository actionRepository;

    private User owner;
    private Room room;

    @BeforeEach
    void setUp() {
        owner = saveUser(UserRole.ROLE_OWNER, "Dueño");
        Property property = propertyRepository.save(Property.builder()
                .owner(owner).title("Casa").address("Jr. Lima 100").city("Abancay").build());
        room = roomRepository.save(Room.builder()
                .property(property).title("Cuarto con opiniones")
                .pricePerMonth(new BigDecimal("400.00")).roomType(RoomType.ROOM).status(RoomStatus.AVAILABLE)
                .publicationFeePaid(true).publicationFeeAmount(BigDecimal.ZERO)
                .build());
    }

    @Test
    void removingAReviewHidesItRecomputesTheRatingAndCannotBeRepeated() throws Exception {
        User good = saveUser(UserRole.ROLE_TENANT, "Lucía");
        User rude = saveUser(UserRole.ROLE_TENANT, "Troll");
        Reservation goodStay = completedStay(good);
        Reservation rudeStay = completedStay(rude);
        review(good, goodStay, 5, "Muy limpio y tranquilo");
        review(rude, rudeStay, 1, "Texto ofensivo");

        assertThat(roomRepository.findById(room.getId()).orElseThrow().getAverageRating()).isEqualTo(3.0);
        mockMvc.perform(get("/api/v1/admin/reviews").with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.comment == 'Texto ofensivo')].roomTitle").value("Cuarto con opiniones"))
                .andExpect(jsonPath("$.data[?(@.comment == 'Texto ofensivo')].status").value("PUBLISHED"));

        long rudeId = reviewRepository.findByRoomId(room.getId()).stream()
                .filter(r -> r.getRating() == 1).findFirst().orElseThrow().getId();
        mockMvc.perform(delete("/api/v1/admin/reviews/" + rudeId).param("reason", "Insultos").with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REMOVED"));

        mockMvc.perform(get("/api/v1/reviews/room/" + room.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].rating").value(5));
        Room refreshed = roomRepository.findById(room.getId()).orElseThrow();
        assertThat(refreshed.getAverageRating()).isEqualTo(5.0);
        assertThat(refreshed.getTotalReviews()).isEqualTo(1);

        // El autor no puede volver a publicarla con la misma reserva
        mockMvc.perform(post("/api/v1/reviews").with(as(rude)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingId\":" + rudeStay.getId() + ",\"rating\":1,\"comment\":\"Otra vez\"}"))
                .andExpect(status().isConflict());

        assertThat(actionRepository.findAll()).anySatisfy(a -> {
            assertThat(a.getAction()).isEqualTo(AdminActionType.REVIEW_DELETED);
            assertThat(a.getTargetId()).isEqualTo(rudeId);
            assertThat(a.getTargetLabel()).isEqualTo("Opinión de Troll Prueba en «Cuarto con opiniones»");
            assertThat(a.getDetail()).isEqualTo("Insultos · 1★ «Texto ofensivo»");
        });
    }

    @Test
    void onlyTheAdminModerates() throws Exception {
        mockMvc.perform(get("/api/v1/admin/reviews").with(as(owner))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/admin/reviews/1").with(as(owner))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/admin/reviews/999999").with(asAdmin())).andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------- helpers

    private Reservation completedStay(User tenant) {
        return reservationRepository.save(Reservation.builder()
                .room(room).tenant(tenant).status(ReservationStatus.COMPLETED).months(1)
                .startDate(LocalDate.now().minusMonths(2)).endDate(LocalDate.now().minusMonths(1))
                .totalPrice(new BigDecimal("400.00")).initialPayment(new BigDecimal("400.00"))
                .build());
    }

    private void review(User tenant, Reservation stay, int rating, String comment) throws Exception {
        mockMvc.perform(post("/api/v1/reviews").with(as(tenant)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingId\":" + stay.getId() + ",\"rating\":" + rating + ",\"comment\":\"" + comment + "\"}"))
                .andExpect(status().is2xxSuccessful());
    }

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
