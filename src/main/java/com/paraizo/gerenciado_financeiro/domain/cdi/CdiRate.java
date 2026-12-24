package com.paraizo.gerenciado_financeiro.domain.cdi;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Taxa DI de um dia util, em % ao dia (serie 12 do SGS do Banco Central). Cache local para nao
 * consultar a API a cada calculo. Dias sem linha dentro do periodo conhecido sao fins de semana/feriados.
 */
@Entity
@Table(name = "cdi_rate")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class CdiRate {
    @Id
    @Column(name = "rate_date")
    private LocalDate date;

    @Column(name = "daily_rate", nullable = false, precision = 12, scale = 8)
    private BigDecimal dailyRate;
}
