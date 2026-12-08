package com.roomix.api.repository;

import com.roomix.api.entity.Favorite;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface FavoriteRepository extends JpaRepository<Favorite, Long> {
    Optional<Favorite> findByUserIdAndRoomId(Long userId, Long roomId);
    boolean existsByUserIdAndRoomId(Long userId, Long roomId);
    Page<Favorite> findByUserId(Long userId, Pageable pageable);
    void deleteByUserIdAndRoomId(Long userId, Long roomId);

    /** Al eliminar una publicación, sale de los favoritos de todos. */
    @Modifying
    @Query("delete from Favorite f where f.room.id = :roomId")
    void deleteByRoomId(@Param("roomId") Long roomId);
}