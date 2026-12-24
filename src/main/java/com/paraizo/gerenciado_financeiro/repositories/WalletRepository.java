package com.paraizo.gerenciado_financeiro.repositories;

import com.paraizo.gerenciado_financeiro.domain.wallet.Wallet;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface WalletRepository extends JpaRepository<Wallet, UUID> {
}
