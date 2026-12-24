package com.paraizo.gerenciado_financeiro.repositories;

import com.paraizo.gerenciado_financeiro.domain.piggybank.PiggyBankMovement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface PiggyBankMovementRepository extends JpaRepository<PiggyBankMovement, UUID> {

    List<PiggyBankMovement> findAllByPiggyBankIdOrderByDateAscCreatedAtAsc(UUID piggyBankId);

    List<PiggyBankMovement> findAllByPiggyBankIdOrderByDateDescCreatedAtDesc(UUID piggyBankId);

    /**
     * Quanto saiu da conta para cofrinhos ate uma data: guardado menos resgatado, so das movimentacoes
     * que mexem no saldo da conta.
     */
    @Query("""
            select coalesce(sum(case when m.kind = com.paraizo.gerenciado_financeiro.domain.piggybank.MovementKind.DEPOSIT
                                     then m.amount else -m.amount end), 0)
            from PiggyBankMovement m
            where m.piggyBank.wallet.id = :walletId and m.affectsWallet = true and m.date <= :until
            """)
    BigDecimal netMovedFromWallet(@Param("walletId") UUID walletId, @Param("until") LocalDate until);
}
