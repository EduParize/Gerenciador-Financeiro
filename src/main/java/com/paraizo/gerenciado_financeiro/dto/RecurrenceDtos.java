package com.paraizo.gerenciado_financeiro.dto;

import com.paraizo.gerenciado_financeiro.domain.recurrence.Recurrence;
import com.paraizo.gerenciado_financeiro.domain.transaction.TransactionType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public final class RecurrenceDtos {
    private RecurrenceDtos() {
    }

    /** Edicao de um fixo: vale para o modelo e para os lancamentos de hoje em diante. */
    public record RecurrenceRequest(
            @NotBlank @Size(max = 120) String description,
            @NotNull @Positive @Digits(integer = 13, fraction = 2) BigDecimal amount,
            @NotNull UUID categoryId,
            @NotNull UUID walletId) {
    }

    public record RecurrenceResponse(
            UUID id,
            TransactionType type,
            String description,
            BigDecimal amount,
            CategoryDtos.CategoryResponse category,
            UUID walletId,
            String walletName,
            LocalDate startDate,
            LocalDate endDate,
            /** Proxima ocorrencia a partir de hoje; nulo quando encerrado. */
            LocalDate nextDate,
            boolean active) {

        public static RecurrenceResponse from(Recurrence r, LocalDate today) {
            boolean active = r.isActive(today);
            return new RecurrenceResponse(
                    r.getId(), r.getType(), r.getDescription(), r.getAmount(),
                    CategoryDtos.CategoryResponse.from(r.getCategory()),
                    r.getWallet().getId(), r.getWallet().getName(),
                    r.getStartDate(), r.getEndDate(),
                    active ? r.nextOccurrenceFrom(today) : null,
                    active);
        }
    }
}
