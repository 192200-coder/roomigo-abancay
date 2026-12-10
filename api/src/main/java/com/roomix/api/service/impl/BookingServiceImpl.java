package com.roomix.api.service.impl;

import com.roomix.api.dto.request.BookingRequestDto;
import com.roomix.api.dto.response.BookingResponseDto;
import com.roomix.api.entity.Reservation;
import com.roomix.api.entity.Review;
import com.roomix.api.entity.Room;
import com.roomix.api.entity.User;
import com.roomix.api.entity.enums.PaymentStatus;
import com.roomix.api.entity.enums.ReservationStatus;
import com.roomix.api.entity.enums.RoomStatus;
import com.roomix.api.exception.BadRequestException;
import com.roomix.api.exception.ConflictException;
import com.roomix.api.exception.ResourceNotFoundException;
import com.roomix.api.exception.UnauthorizedException;
import com.roomix.api.mapper.BookingMapper;
import com.roomix.api.repository.PaymentRepository;
import com.roomix.api.repository.ReservationRepository;
import com.roomix.api.repository.ReviewRepository;
import com.roomix.api.repository.RoomRepository;
import com.roomix.api.repository.UserRepository;
import com.roomix.api.service.BookingService;
import com.roomix.api.service.ReviewRules;
import com.roomix.api.event.DomainEvents;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BookingServiceImpl implements BookingService {

    private final ReservationRepository reservationRepository;
    private final ReviewRepository reviewRepository;
    private final PaymentRepository paymentRepository;
    private final RoomRepository roomRepository;
    private final UserRepository userRepository;
    private final BookingMapper bookingMapper;
    private final ApplicationEventPublisher events;

    @Override
    @Transactional
    public BookingResponseDto createBooking(BookingRequestDto request, String tenantEmail) {
        int months = request.getMonths();
        LocalDate startDate = request.getStartDate();
        LocalDate endDate = startDate.plusMonths(months);

        Room room = roomRepository.findById(request.getRoomId())
                .orElseThrow(() -> new ResourceNotFoundException("Habitación no encontrada"));

        if (room.isForSale()) {
            throw new BadRequestException("Esta publicación está en venta: no se reserva. Agenda una visita con el propietario.");
        }

        if (room.getStatus() != RoomStatus.AVAILABLE) {
            throw new BadRequestException("La habitación no se encuentra disponible para reserva");
        }

        if (reservationRepository.existsOverlappingReservation(room.getId(), startDate, endDate)) {
            throw new ConflictException("Ya existe una reserva confirmada o pendiente para esta habitación en las fechas seleccionadas.");
        }

        User tenant = userRepository.findByEmail(tenantEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Inquilino no encontrado"));

        // Total = renta mensual × meses contratados + depósito de garantía (una sola vez)
        BigDecimal totalPrice = room.getPricePerMonth()
                .multiply(BigDecimal.valueOf(months))
                .add(room.getDepositPrice());
        // Lo que se cobra al pagar la reserva aprobada: primer mes + depósito
        BigDecimal initialPayment = room.getPricePerMonth().add(room.getDepositPrice());

        Reservation reservation = Reservation.builder()
                .room(room)
                .tenant(tenant)
                .startDate(startDate)
                .endDate(endDate)
                .months(months)
                .totalPrice(totalPrice)
                .initialPayment(initialPayment)
                .status(ReservationStatus.PENDING)
                .notes(request.getNotes())
                .build();

        // La habitación permanece disponible en el Landing Page hasta que el propietario acepte y confirme la reserva
        Reservation saved = reservationRepository.save(reservation);
        events.publishEvent(new DomainEvents.BookingRequested(saved.getId()));
        return bookingMapper.toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public BookingResponseDto getBookingById(Long id, String userEmail) {
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reserva no encontrada con ID: " + id));

        boolean isTenant = reservation.getTenant().getEmail().equals(userEmail);
        boolean isOwner = reservation.getRoom().getProperty().getOwner().getEmail().equals(userEmail);

        if (!isTenant && !isOwner) {
            throw new UnauthorizedException("No tiene permisos para ver esta reserva");
        }

        return bookingMapper.toDto(reservation);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponseDto> getTenantBookings(String tenantEmail) {
        User tenant = userRepository.findByEmail(tenantEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Inquilino no encontrado"));

        List<Reservation> reservations = reservationRepository.findByTenantId(tenant.getId());
        Map<Long, Review> reviews = reservations.isEmpty() ? Map.of()
                : reviewRepository.findByReservationIdIn(reservations.stream().map(Reservation::getId).toList()).stream()
                        .collect(Collectors.toMap(r -> r.getReservation().getId(), r -> r, (a, b) -> a));
        LocalDate today = ReviewRules.today();
        return reservations.stream()
                .map(reservation -> {
                    BookingResponseDto dto = bookingMapper.toDto(reservation);
                    Review review = reviews.get(reservation.getId());
                    dto.setCanReview(review == null && ReviewRules.stayAllowsReview(reservation, today));
                    if (review != null) {
                        dto.setReviewRating(review.getRating());
                        dto.setReviewStatus(review.getStatus());
                    }
                    return dto;
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponseDto> getOwnerBookings(String ownerEmail) {
        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Propietario no encontrado"));

        List<Reservation> reservations = reservationRepository.findByRoomPropertyOwnerId(owner.getId());
        LocalDate today = ReviewRules.today();
        return reservations.stream()
                .map(reservation -> {
                    BookingResponseDto dto = bookingMapper.toDto(reservation);
                    dto.setCanComplete(reservation.getStatus() == ReservationStatus.CONFIRMED
                            && dto.getPaymentStatus() == PaymentStatus.COMPLETED
                            && stayStarted(reservation, today));
                    return dto;
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public BookingResponseDto updateBookingStatus(Long bookingId, String newStatus, String userEmail) {
        Reservation reservation = reservationRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Reserva no encontrada"));

        boolean isOwner = reservation.getRoom().getProperty().getOwner().getEmail().equals(userEmail);
        if (!isOwner) {
            throw new UnauthorizedException("No posee permisos para modificar el estado de esta reserva");
        }

        ReservationStatus status;
        try {
            status = ReservationStatus.valueOf(newStatus.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Estado de reserva no válido: " + newStatus);
        }

        ReservationStatus current = reservation.getStatus();
        if (current == status) {
            return bookingMapper.toDto(reservation); // doble clic o reintento: sin cambios ni avisos
        }
        ensureTransitionAllowed(reservation, current, status);
        reservation.setStatus(status);

        // Al aprobar (CONFIRMED) el cuarto sigue publicado: pasa a RENTED recién cuando el
        // inquilino paga por Mercado Pago (ver PaymentReconciler). Las fechas ya quedan
        // protegidas porque existsOverlappingReservation considera reservas confirmadas.
        // Solo se libera un cuarto alquilado: uno en moderación o en mantenimiento sigue igual.
        // Al concluir la estadía el cuarto también vuelve a estar disponible.
        if (status == ReservationStatus.REJECTED || status == ReservationStatus.CANCELLED
                || status == ReservationStatus.COMPLETED) {
            Room room = reservation.getRoom();
            if (room.getStatus() == RoomStatus.RENTED) {
                room.setStatus(RoomStatus.AVAILABLE);
                roomRepository.save(room);
            }
        }

        Reservation updated = reservationRepository.save(reservation);
        events.publishEvent(new DomainEvents.BookingStatusChanged(updated.getId(), status));
        return bookingMapper.toDto(updated);
    }

    /**
     * Ciclo de vida de una reserva:
     * <pre>
     * PENDING   -> CONFIRMED | REJECTED | CANCELLED
     * CONFIRMED -> CANCELLED (solo sin pago acreditado) | COMPLETED (con pago acreditado y estadía iniciada)
     * REJECTED, CANCELLED, COMPLETED: finales
     * </pre>
     * Una reserva pagada no se cancela desde RoomiGo: el cobro está en Mercado Pago y primero hay que
     * reembolsarlo; al llegar el reembolso (webhook) el pago pasa a REFUNDED y ya se puede cancelar.
     */
    private void ensureTransitionAllowed(Reservation reservation, ReservationStatus from, ReservationStatus to) {
        boolean allowed = switch (from) {
            case PENDING -> to == ReservationStatus.CONFIRMED || to == ReservationStatus.REJECTED
                    || to == ReservationStatus.CANCELLED;
            case CONFIRMED -> to == ReservationStatus.CANCELLED || to == ReservationStatus.COMPLETED;
            case REJECTED, CANCELLED, COMPLETED -> false;
        };
        if (!allowed) {
            throw new ConflictException("La reserva está " + label(from) + " y no puede pasar a " + label(to) + ".");
        }
        if (from != ReservationStatus.CONFIRMED) return;

        boolean paid = paymentRepository.findByReservationId(reservation.getId())
                .map(p -> p.getStatus() == PaymentStatus.COMPLETED)
                .orElse(false);
        if (to == ReservationStatus.CANCELLED && paid) {
            throw new ConflictException("Esta reserva ya fue pagada por Mercado Pago. Para anularla, primero hay que "
                    + "reembolsar el pago desde la cuenta de Mercado Pago de RoomiGo.");
        }
        if (to == ReservationStatus.COMPLETED && !paid) {
            throw new ConflictException("Solo se puede dar por concluida una reserva con el pago acreditado.");
        }
        if (to == ReservationStatus.COMPLETED && !stayStarted(reservation, ReviewRules.today())) {
            throw new ConflictException("La estadía empieza el " + reservation.getStartDate()
                    + ": se puede concluir desde ese día.");
        }
    }

    private static boolean stayStarted(Reservation reservation, LocalDate today) {
        return reservation.getStartDate() != null && !reservation.getStartDate().isAfter(today);
    }

    private static String label(ReservationStatus status) {
        return switch (status) {
            case PENDING -> "pendiente";
            case CONFIRMED -> "aprobada";
            case REJECTED -> "rechazada";
            case CANCELLED -> "cancelada";
            case COMPLETED -> "concluida";
        };
    }
}
