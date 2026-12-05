package com.roomix.api.repository;

import com.roomix.api.entity.User;
import com.roomix.api.entity.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * Gasta la publicación gratis de la cuenta. Devuelve 1 si estaba disponible y 0 si ya se había usado;
     * al ser un único UPDATE, dos publicaciones creadas a la vez no pueden salir gratis las dos.
     */
    @Modifying
    @Query("UPDATE User u SET u.freePublicationUsed = true WHERE u.id = :id AND u.freePublicationUsed = false")
    int claimFreePublication(@Param("id") Long id);

    @EntityGraph(attributePaths = "role")
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
    long countByRoleName(UserRole roleName);
}
