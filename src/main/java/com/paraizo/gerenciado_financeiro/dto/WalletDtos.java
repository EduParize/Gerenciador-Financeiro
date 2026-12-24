package com.paraizo.gerenciado_financeiro.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public final class WalletDtos {
    private WalletDtos() {
    }

    public record WalletRequest(
            @NotBlank @Size(max = 60) String name,
            @Size(max = 255) String description,
            @NotNull BigDecimal initialBalance) {
    }

    /** {@code balance} = saldo inicial + entradas - saidas ate hoje. */
    public record WalletResponse(UUID id, String name, String description,
                                 BigDecimal initialBalance, BigDecimal balance) {
    }
}
