package com.paraizo.gerenciado_financeiro.repositories;

import com.paraizo.gerenciado_financeiro.domain.piggybank.PiggyBank;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PiggyBankRepository extends JpaRepository<PiggyBank, UUID> {

    boolean existsByWalletId(UUID walletId);
}
