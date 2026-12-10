package com.roomix.api;

import com.roomix.api.entity.Reservation;
import com.roomix.api.entity.enums.ReservationStatus;
import com.roomix.api.service.ReviewRules;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class ReviewRulesTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 9);

    @Test
    void confirmedStayIsReviewableFromItsStartDate() {
        assertThat(ReviewRules.stayAllowsReview(stay(ReservationStatus.CONFIRMED, TODAY.plusDays(1)), TODAY)).isFalse();
        assertThat(ReviewRules.stayAllowsReview(stay(ReservationStatus.CONFIRMED, TODAY), TODAY)).isTrue();
        assertThat(ReviewRules.stayAllowsReview(stay(ReservationStatus.CONFIRMED, TODAY.minusMonths(1)), TODAY)).isTrue();
    }

    @Test
    void completedIsReviewableAndTheRestIsNot() {
        assertThat(ReviewRules.stayAllowsReview(stay(ReservationStatus.COMPLETED, TODAY.plusDays(5)), TODAY)).isTrue();
        for (ReservationStatus status : new ReservationStatus[]{ReservationStatus.PENDING, ReservationStatus.REJECTED, ReservationStatus.CANCELLED}) {
            assertThat(ReviewRules.stayAllowsReview(stay(status, TODAY.minusDays(3)), TODAY)).as(status.name()).isFalse();
        }
    }

    @Test
    void publicNameIsFirstNameAndInitial() {
        assertThat(ReviewRules.publicAuthorName("Flor", "Quispe Ramos")).isEqualTo("Flor Q.");
        assertThat(ReviewRules.publicAuthorName("María José", "ñahui")).isEqualTo("María Ñ.");
        assertThat(ReviewRules.publicAuthorName("Kevin", null)).isEqualTo("Kevin");
        assertThat(ReviewRules.publicAuthorName("  ", "  ")).isEqualTo("Inquilino de RoomiGo");
        assertThat(ReviewRules.publicAuthorName(null, "Tito")).isEqualTo("T.");
    }

    private static Reservation stay(ReservationStatus status, LocalDate start) {
        return Reservation.builder().status(status).startDate(start).endDate(start.plusMonths(1)).months(1).build();
    }
}
