package com.paraizo.gerenciado_financeiro.domain.piggybank;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Dinheiro guardado ou resgatado de um cofrinho. Nao e entrada nem saida do mes. */
@Entity
@Table(name = "piggy_bank_movement")
@Getter
@Setter
@NoArgsConstructor
public class PiggyBankMovement {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "piggy_bank_id", nullable = false)
    private PiggyBank piggyBank;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MovementKind kind;

    /** Sempre positivo; o sentido vem de {@link #kind}. */
    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(name = "movement_date", nullable = false)
    private LocalDate date;

    /**
     * true: o dinheiro saiu (ou voltou) do saldo da conta do cofrinho. false: dinheiro que ja estava
     * guardado em outro lugar e so foi registrado aqui.
     */
    @Column(name = "affects_wallet", nullable = false)
    private boolean affectsWallet;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    /** Valor com sinal: positivo ao guardar, negativo ao resgatar. */
    public BigDecimal signedAmount() {
        return kind == MovementKind.DEPOSIT ? amount : amount.negate();
    }
}
