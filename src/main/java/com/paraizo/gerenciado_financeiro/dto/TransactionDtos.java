package com.paraizo.gerenciado_financeiro.dto;

import com.paraizo.gerenciado_financeiro.domain.transaction.RepeatMode;
import com.paraizo.gerenciado_financeiro.domain.transaction.Transaction;
import com.paraizo.gerenciado_financeiro.domain.transaction.TransactionType;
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

public final class TransactionDtos {
    private TransactionDtos() {
    }

    /**
     * {@code repeatMode}/{@code repeatCount} so valem na criacao: INSTALLMENT divide {@code amount}
     * em N parcelas mensais; RECURRING repete o mesmo valor por N meses; FIXED repete todo mes sem fim
     * (ignora repeatCount).
     */
    public record TransactionRequest(
            @NotNull TransactionType type,
            @NotBlank @Size(max = 120) String description,
            @NotNull @Positive @Digits(integer = 13, fraction = 2) BigDecimal amount,
            @NotNull LocalDate date,
            @NotNull UUID categoryId,
            @NotNull UUID walletId,
            RepeatMode repeatMode,
            @Min(1) @Max(120) Integer repeatCount) {
    }

    public record TransactionResponse(
            UUID id,
            TransactionType type,
            String description,
            BigDecimal amount,
            LocalDate date,
            CategoryDtos.CategoryResponse category,
            UUID walletId,
            String walletName,
            UUID groupId,
            Integer installmentNumber,
            Integer installmentTotal,
            /** Lancamento fixo que gerou esta transacao, se houver. */
            UUID recurrenceId,
            /** Cofrinho cujo rendimento gerou esta entrada automatica. */
            UUID piggyBankId) {

        public static TransactionResponse from(Transaction t) {
            return new TransactionResponse(
                    t.getId(), t.getType(), t.getDescription(), t.getAmount(), t.getDate(),
                    CategoryDtos.CategoryResponse.from(t.getCategory()),
                    t.getWallet().getId(), t.getWallet().getName(),
                    t.getGroupId(), t.getInstallmentNumber(), t.getInstallmentTotal(),
                    t.getRecurrence() == null ? null : t.getRecurrence().getId(),
                    t.getPiggyBank() == null ? null : t.getPiggyBank().getId());
        }
    }
}
