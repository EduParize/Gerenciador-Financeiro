package com.paraizo.gerenciado_financeiro.dto;

import com.paraizo.gerenciado_financeiro.domain.category.Category;
import com.paraizo.gerenciado_financeiro.domain.transaction.TransactionType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public final class CategoryDtos {
    private CategoryDtos() {
    }

    public record CategoryRequest(
            @NotBlank @Size(max = 60) String name,
            @NotNull TransactionType type,
            @NotNull @Min(1) @Max(8) Integer colorSlot) {
    }

    public record CategoryResponse(UUID id, String name, TransactionType type, Integer colorSlot) {
        public static CategoryResponse from(Category c) {
            return new CategoryResponse(c.getId(), c.getName(), c.getType(), c.getColorSlot());
        }
    }
}
