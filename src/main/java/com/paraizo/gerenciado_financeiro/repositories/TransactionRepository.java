package com.paraizo.gerenciado_financeiro.repositories;

import com.paraizo.gerenciado_financeiro.domain.transaction.Transaction;
import com.paraizo.gerenciado_financeiro.domain.transaction.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface TransactionRepository extends JpaRepository<Transaction, UUID> {

    @Query("""
            select t from Transaction t
            join fetch t.category
            join fetch t.wallet
            where t.date between :start and :end
            order by t.date desc, t.createdAt desc
            """)
    List<Transaction> findAllInPeriod(@Param("start") LocalDate start, @Param("end") LocalDate end);

    List<Transaction> findAllByGroupId(UUID groupId);

    List<Transaction> findAllByGroupIdAndDateGreaterThanEqual(UUID groupId, LocalDate from);

    List<Transaction> findAllByRecurrenceId(UUID recurrenceId);

    List<Transaction> findAllByRecurrenceIdAndDateGreaterThanEqual(UUID recurrenceId, LocalDate from);

    boolean existsByCategoryId(UUID categoryId);

    boolean existsByWalletId(UUID walletId);

    List<Transaction> findAllByPiggyBankId(UUID piggyBankId);

    @Query("select coalesce(sum(t.amount), 0) from Transaction t where t.piggyBank.id = :piggyBankId")
    BigDecimal sumYields(@Param("piggyBankId") UUID piggyBankId);

    /** Soma das transacoes de uma conta ate uma data (inclusive), por tipo. Rendimentos de cofrinho ficam no cofrinho. */
    @Query("""
            select coalesce(sum(t.amount), 0) from Transaction t
            where t.wallet.id = :walletId and t.type = :type and t.date <= :until
              and t.piggyBank is null
            """)
    BigDecimal sumByWalletAndType(@Param("walletId") UUID walletId,
                                  @Param("type") TransactionType type,
                                  @Param("until") LocalDate until);
}
