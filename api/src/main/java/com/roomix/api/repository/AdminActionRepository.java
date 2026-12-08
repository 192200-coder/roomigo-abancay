package com.roomix.api.repository;

import com.roomix.api.entity.AdminAction;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AdminActionRepository extends JpaRepository<AdminAction, Long> {

    /** Las más recientes primero. */
    List<AdminAction> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);
}
