package com.paraizo.gerenciado_financeiro.domain.budget;

import com.paraizo.gerenciado_financeiro.domain.category.Category;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;

/** Limite de gastos de uma categoria de saida em um mes. */
@Entity
@Table(name = "budget", uniqueConstraints = @UniqueConstraint(columnNames = {"category_id", "budget_year", "budget_month"}))
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class Budget {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(name = "budget_year", nullable = false)
    private Integer year;

    @Column(name = "budget_month", nullable = false)
    private Integer month;

    @Column(name = "limit_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal limitAmount;

    public YearMonth getPeriod() {
        return YearMonth.of(year, month);
    }

    public void setPeriod(YearMonth period) {
        this.year = period.getYear();
        this.month = period.getMonthValue();
    }
}
