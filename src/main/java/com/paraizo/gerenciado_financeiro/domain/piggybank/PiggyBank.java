package com.paraizo.gerenciado_financeiro.domain.piggybank;

import com.paraizo.gerenciado_financeiro.domain.wallet.Wallet;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Cofrinho (caixinha) que rende um percentual do CDI. O saldo vem das movimentacoes
 * (guardar/resgatar) mais os rendimentos, que viram transacoes de entrada automaticas.
 */
@Entity
@Table(name = "piggy_bank")
@Getter
@Setter
@NoArgsConstructor
public class PiggyBank {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    /** Conta a que o cofrinho pertence: e dela que sai/volta o dinheiro quando o usuario escolhe. */
    @ManyToOne(optional = false)
    @JoinColumn(name = "wallet_id", nullable = false)
    private Wallet wallet;

    @Column(name = "color_slot", nullable = false)
    private Integer colorSlot;

    /** Objetivo opcional (ex.: R$ 10.000 para a viagem). */
    @Column(name = "target_amount", precision = 15, scale = 2)
    private BigDecimal targetAmount;

    /**
     * Historico do percentual do CDI: mudar o percentual vale dali em diante, sem refazer o
     * rendimento ja passado.
     */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "piggy_bank_rate", joinColumns = @JoinColumn(name = "piggy_bank_id"))
    @OrderBy("effectiveFrom")
    private List<RatePeriod> rates = new ArrayList<>();

    /** Percentual do CDI vigente hoje. */
    public BigDecimal currentPercentage() {
        return rates.get(rates.size() - 1).getCdiPercentage();
    }

    public BigDecimal percentageOn(LocalDate day) {
        BigDecimal pct = rates.get(0).getCdiPercentage();
        for (RatePeriod p : rates) {
            if (!p.getEffectiveFrom().isAfter(day)) {
                pct = p.getCdiPercentage();
            }
        }
        return pct;
    }

    /** Muda o percentual a partir de {@code from}; varias mudancas no mesmo dia ficam so com a ultima. */
    public void changePercentage(BigDecimal pct, LocalDate from) {
        if (!rates.isEmpty() && rates.get(rates.size() - 1).getCdiPercentage().compareTo(pct) == 0) {
            return;
        }
        rates.removeIf(p -> !p.getEffectiveFrom().isBefore(from));
        rates.add(new RatePeriod(from, pct));
    }
}
