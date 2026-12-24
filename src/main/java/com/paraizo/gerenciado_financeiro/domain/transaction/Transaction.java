package com.paraizo.gerenciado_financeiro.domain.transaction;

import com.paraizo.gerenciado_financeiro.domain.category.Category;
import com.paraizo.gerenciado_financeiro.domain.piggybank.PiggyBank;
import com.paraizo.gerenciado_financeiro.domain.recurrence.Recurrence;
import com.paraizo.gerenciado_financeiro.domain.wallet.Wallet;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "transactions",
        indexes = @Index(name = "idx_transactions_date", columnList = "transaction_date"),
        // impede gerar a mesma ocorrencia de um fixo duas vezes
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_transactions_recurrence_seq", columnNames = {"recurrence_id", "recurrence_seq"}),
                // um rendimento por cofrinho por mes
                @UniqueConstraint(name = "uk_transactions_piggy_bank_month", columnNames = {"piggy_bank_id", "yield_month"})})
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class Transaction {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionType type;

    @Column(nullable = false)
    private String description;

    /**
     * Sempre positivo; o sinal vem do tipo. As colunas se chamam amount/transaction_date
     * porque VALUE e DATE sao palavras reservadas no H2.
     */
    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(name = "transaction_date", nullable = false)
    private LocalDate date;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "wallet_id", nullable = false)
    private Wallet wallet;

    /** Agrupa transacoes criadas juntas (parcelas ou recorrencia por N meses). Nulo para avulsa e para fixos. */
    @Column(name = "group_id")
    private UUID groupId;

    @Column(name = "installment_number")
    private Integer installmentNumber;

    @Column(name = "installment_total")
    private Integer installmentTotal;

    /** Lancamento fixo (sem fim) que gerou esta transacao, se houver. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recurrence_id")
    private Recurrence recurrence;

    /** Numero da ocorrencia dentro do fixo (0 = primeira). */
    @Column(name = "recurrence_seq")
    private Integer recurrenceSeq;

    /**
     * Rendimento automatico de um cofrinho (entrada gerada pelo sistema). Nao entra no saldo da conta:
     * o dinheiro fica no cofrinho. Nao pode ser editado nem apagado pelo usuario.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "piggy_bank_id")
    private PiggyBank piggyBank;

    /** Mes do rendimento (yyyy-MM) quando {@link #piggyBank} esta preenchido. */
    @Column(name = "yield_month", length = 7)
    private String yieldMonth;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;
}
