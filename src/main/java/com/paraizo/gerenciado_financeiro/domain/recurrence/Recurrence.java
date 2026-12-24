package com.paraizo.gerenciado_financeiro.domain.recurrence;

import com.paraizo.gerenciado_financeiro.domain.category.Category;
import com.paraizo.gerenciado_financeiro.domain.transaction.TransactionType;
import com.paraizo.gerenciado_financeiro.domain.wallet.Wallet;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Lancamento fixo mensal sem fim definido (salario, aluguel, assinatura...).
 * As transacoes de cada mes sao geradas sob demanda por {@code RecurrenceService.generateUntil}:
 * a ocorrencia de numero N (0, 1, 2...) cai em {@code startDate.plusMonths(N)}.
 */
@Entity
@Table(name = "recurrence")
@Getter
@Setter
@NoArgsConstructor
public class Recurrence {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionType type;

    @Column(nullable = false)
    private String description;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @ManyToOne(optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @ManyToOne(optional = false)
    @JoinColumn(name = "wallet_id", nullable = false)
    private Wallet wallet;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    /** Ultimo dia em que pode haver ocorrencia; nulo = sem fim. */
    @Column(name = "end_date")
    private LocalDate endDate;

    /**
     * Quantas ocorrencias ja foram geradas. Uma ocorrencia apagada pelo usuario nao volta,
     * porque a geracao continua deste contador e nao "preenche buracos".
     */
    @Column(name = "generated_count", nullable = false)
    private int generatedCount;

    public LocalDate occurrenceDate(int seq) {
        return startDate.plusMonths(seq);
    }

    public LocalDate nextDate() {
        return occurrenceDate(generatedCount);
    }

    /** Primeira data de ocorrencia em ou depois de {@code day} (ignora as que o usuario apagou). */
    public LocalDate nextOccurrenceFrom(LocalDate day) {
        int seq = 0;
        if (day.isAfter(startDate)) {
            seq = (int) java.time.temporal.ChronoUnit.MONTHS.between(startDate.withDayOfMonth(1), day.withDayOfMonth(1));
            if (occurrenceDate(seq).isBefore(day)) {
                seq++;
            }
        }
        LocalDate next = occurrenceDate(seq);
        return endDate != null && next.isAfter(endDate) ? null : next;
    }

    /** Ativo enquanto nao foi encerrado (encerrar hoje ja conta como inativo). */
    public boolean isActive(LocalDate today) {
        return endDate == null || endDate.isAfter(today);
    }
}
