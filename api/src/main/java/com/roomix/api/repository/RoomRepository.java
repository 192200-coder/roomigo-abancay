package com.roomix.api.repository;

import com.roomix.api.entity.Room;
import com.roomix.api.entity.enums.RoomStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface RoomRepository extends JpaRepository<Room, Long>, JpaSpecificationExecutor<Room> {

    Page<Room> findByPropertyOwnerId(Long ownerId, Pageable pageable);

    /** Todas las publicaciones de un propietario, de la más nueva a la más antigua (gestión de usuarios). */
    List<Room> findByPropertyOwnerIdOrderByCreatedAtDesc(Long ownerId);

    /** [id del propietario, cantidad de publicaciones] para la lista de usuarios del administrador. */
    @Query("select p.owner.id, count(r) from Room r join r.property p group by p.owner.id")
    List<Object[]> countRoomsByOwner();

    long countByPropertyOwnerId(Long ownerId);

    boolean existsByPropertyId(Long propertyId);

    @Query("SELECT r FROM Room r " +
            "LEFT JOIN FETCH r.property p " +
            "LEFT JOIN FETCH r.images " +
            "LEFT JOIN FETCH r.amenities " +
            "WHERE r.id = :id")
    Optional<Room> findByIdWithDetails(@Param("id") Long id);

    long countByStatus(RoomStatus status);

    /** Solo la portada, sin cargar la publicación entera (la columna puede traer una foto en base64). */
    @Query("SELECT r.mainImageUrl FROM Room r WHERE r.id = :id")
    Optional<String> findMainImageUrlById(@Param("id") Long id);

    /** Fotos de la galería en el mismo orden que la ficha; con {@code PageRequest.of(n, 1)} trae solo la n-ésima. */
    @Query("SELECT i.imageUrl FROM RoomImage i WHERE i.room.id = :roomId ORDER BY i.displayOrder ASC, i.id ASC")
    List<String> findImageUrlsByRoomId(@Param("roomId") Long roomId, Pageable pageable);

    List<Room> findByStatusOrderByCreatedAtDesc(RoomStatus status);

    long countByPublicationFeePaidFalse();

    /** Suma de las tarifas de publicación cobradas (las gratis cuentan 0). */
    @Query("SELECT COALESCE(SUM(r.publicationFeeAmount), 0) FROM Room r WHERE r.publicationFeePaid = true")
    BigDecimal sumPaidPublicationFees();

    /** Las publicaciones que aún no pagan pasan al precio vigente. */
    @Modifying
    @Query("UPDATE Room r SET r.publicationFeeAmount = :fee WHERE r.publicationFeePaid = false")
    int repriceUnpaidPublications(@Param("fee") BigDecimal fee);

    /** Con precio 0, las publicaciones que aún no pagan quedan cubiertas sin costo. */
    @Modifying
    @Query("UPDATE Room r SET r.publicationFeePaid = true, r.publicationFeeAmount = :zero, "
            + "r.paymentMethod = :method, r.paymentReference = null WHERE r.publicationFeePaid = false")
    int waiveUnpaidPublications(@Param("zero") BigDecimal zero, @Param("method") String method);
}