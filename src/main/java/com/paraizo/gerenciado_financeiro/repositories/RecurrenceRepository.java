package com.paraizo.gerenciado_financeiro.repositories;

import com.paraizo.gerenciado_financeiro.domain.recurrence.Recurrence;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface RecurrenceRepository extends JpaRepository<Recurrence, UUID> {

    @Query("select r from Recurrence r join fetch r.category join fetch r.wallet order by r.type, r.description")
    List<Recurrence> findAllWithDetails();

    boolean existsByCategoryId(UUID categoryId);

    boolean existsByWalletId(UUID walletId);
}
