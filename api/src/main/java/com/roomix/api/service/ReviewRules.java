package com.roomix.api.service;

import com.roomix.api.entity.Reservation;
import com.roomix.api.entity.enums.ReservationStatus;

import java.time.LocalDate;
import java.time.ZoneId;

/** Cuándo un inquilino puede calificar su reserva (decisión del 9/12/2026). */
public final class ReviewRules {

    public static final ZoneId LIMA = ZoneId.of("America/Lima");
    public static final int MAX_COMMENT = 1000;

    private ReviewRules() {
    }

    /** Fecha de hoy en Abancay. */
    public static LocalDate today() {
        return LocalDate.now(LIMA);
    }

    /**
     * Concluida, o confirmada con la estadía ya iniciada (no antes de mudarse).
     * No mira si ya existe una opinión: eso lo comprueba quien llama.
     */
    public static boolean stayAllowsReview(Reservation reservation, LocalDate today) {
        if (reservation.getStatus() == ReservationStatus.COMPLETED) return true;
        return reservation.getStatus() == ReservationStatus.CONFIRMED
                && reservation.getStartDate() != null
                && !reservation.getStartDate().isAfter(today);
    }

    /** Nombre público del autor: «Flor Q.». El admin ve el completo. */
    public static String publicAuthorName(String firstName, String lastName) {
        String first = firstName == null ? "" : firstName.strip();
        String last = lastName == null ? "" : lastName.strip();
        if (!first.isEmpty()) {
            first = first.split("\\s+")[0];
        }
        String initial = last.isEmpty() ? "" : last.substring(0, last.offsetByCodePoints(0, 1)).toUpperCase() + ".";
        String name = (first + " " + initial).strip();
        return name.isEmpty() ? "Inquilino de RoomiGo" : name;
    }
}
