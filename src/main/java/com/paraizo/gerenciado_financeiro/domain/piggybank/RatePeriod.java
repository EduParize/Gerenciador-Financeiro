package com.paraizo.gerenciado_financeiro.domain.piggybank;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Percentual do CDI de um cofrinho a partir de uma data. */
@Embeddable
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class RatePeriod {
    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    /** Ex.: 100.00 = 100% do CDI. */
    @Column(name = "cdi_percentage", nullable = false, precision = 6, scale = 2)
    private BigDecimal cdiPercentage;
}
