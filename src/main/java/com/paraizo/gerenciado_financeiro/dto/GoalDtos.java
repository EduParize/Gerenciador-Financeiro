package com.paraizo.gerenciado_financeiro.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public final class GoalDtos {
    private GoalDtos() {
    }

    public record GoalRequest(
            @NotBlank @Size(max = 60) String name,
            @NotNull @Positive @Digits(integer = 13, fraction = 2) BigDecimal targetAmount,
            LocalDate deadline,
            @NotNull @Min(1) @Max(8) Integer colorSlot) {
    }

    /** Valor positivo guarda dinheiro na meta; negativo retira. */
    public record GoalMovementRequest(@NotNull @Digits(integer = 13, fraction = 2) BigDecimal amount) {
    }

    /**
     * {@code monthlyNeeded}: quanto guardar por mes para bater a meta no prazo
     * (nulo sem prazo ou com a meta ja cumprida).
     */
    public record GoalResponse(
            UUID id,
            String name,
            BigDecimal targetAmount,
            BigDecimal savedAmount,
            BigDecimal percentage,
            LocalDate deadline,
            BigDecimal monthlyNeeded,
            Integer colorSlot) {
    }
}
