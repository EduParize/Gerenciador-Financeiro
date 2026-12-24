package com.paraizo.gerenciado_financeiro.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;

public final class BudgetDtos {
    private BudgetDtos() {
    }

    /** Cria ou atualiza o limite da categoria naquele mes. */
    public record BudgetRequest(
            @NotNull UUID categoryId,
            @NotNull YearMonth month,
            @NotNull @Positive @Digits(integer = 13, fraction = 2) BigDecimal limitAmount) {
    }

    /** {@code percentage} = gasto / limite * 100 (pode passar de 100). */
    public record BudgetResponse(
            UUID id,
            CategoryDtos.CategoryResponse category,
            YearMonth month,
            BigDecimal limitAmount,
            BigDecimal spent,
            BigDecimal remaining,
            BigDecimal percentage) {
    }
}
