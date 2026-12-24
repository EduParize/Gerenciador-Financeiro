package com.paraizo.gerenciado_financeiro.dto;

import com.paraizo.gerenciado_financeiro.domain.piggybank.MovementKind;
import com.paraizo.gerenciado_financeiro.domain.piggybank.PiggyBankMovement;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class PiggyBankDtos {
    private PiggyBankDtos() {
    }

    /**
     * {@code initialAmount}/{@code initialDate}/{@code fromWallet} so valem na criacao: registram o
     * primeiro deposito (pode ser numa data passada, e o rendimento desde entao e calculado).
     */
    public record PiggyBankRequest(
            @NotBlank @Size(max = 60) String name,
            @NotNull UUID walletId,
            @NotNull @DecimalMin("1") @DecimalMax("300") @Digits(integer = 3, fraction = 2) BigDecimal cdiPercentage,
            @NotNull @Min(1) @Max(8) Integer colorSlot,
            @Positive @Digits(integer = 13, fraction = 2) BigDecimal targetAmount,
            @PositiveOrZero @Digits(integer = 13, fraction = 2) BigDecimal initialAmount,
            LocalDate initialDate,
            Boolean fromWallet) {
    }

    /** {@code fromWallet}: tira (ao guardar) ou devolve (ao resgatar) o dinheiro do saldo da conta. */
    public record MovementRequest(
            @NotNull MovementKind kind,
            @NotNull @Positive @Digits(integer = 13, fraction = 2) BigDecimal amount,
            @NotNull LocalDate date,
            boolean fromWallet) {
    }

    public record MovementResponse(UUID id, MovementKind kind, BigDecimal amount, LocalDate date, boolean fromWallet) {
        public static MovementResponse from(PiggyBankMovement m) {
            return new MovementResponse(m.getId(), m.getKind(), m.getAmount(), m.getDate(), m.isAffectsWallet());
        }
    }

    public record PiggyBankResponse(
            UUID id,
            String name,
            UUID walletId,
            String walletName,
            Integer colorSlot,
            BigDecimal cdiPercentage,
            /* taxa efetiva ao ano com o CDI atual: ((1 + CDI diario x %)^252 - 1) */
            BigDecimal effectiveAnnualRate,
            BigDecimal targetAmount,
            /* saldo / objetivo x 100; nulo sem objetivo */
            BigDecimal targetPercentage,
            BigDecimal balance,
            /* guardado - resgatado */
            BigDecimal invested,
            BigDecimal totalYield,
            BigDecimal yieldThisMonth,
            /* saldo daqui a 12 meses sem novos depositos, com o CDI atual */
            BigDecimal projectedIn12Months,
            /* algum rendimento usou taxa estimada (API do Banco Central indisponivel) */
            boolean estimated,
            LocalDate since) {
    }

    public record CdiResponse(BigDecimal annualRate, BigDecimal dailyRate, LocalDate date, boolean estimated) {
    }

    public record PiggyBanksOverview(
            CdiResponse cdi,
            BigDecimal totalBalance,
            BigDecimal totalYield,
            BigDecimal yieldThisMonth,
            List<PiggyBankResponse> items) {
    }
}
