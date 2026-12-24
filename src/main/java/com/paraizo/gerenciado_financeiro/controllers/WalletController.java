package com.paraizo.gerenciado_financeiro.controllers;

import com.paraizo.gerenciado_financeiro.dto.WalletDtos.WalletRequest;
import com.paraizo.gerenciado_financeiro.dto.WalletDtos.WalletResponse;
import com.paraizo.gerenciado_financeiro.services.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/wallets")
@RequiredArgsConstructor
public class WalletController {

    private final WalletService walletService;

    @GetMapping
    public List<WalletResponse> list() {
        return walletService.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WalletResponse create(@Valid @RequestBody WalletRequest request) {
        return walletService.create(request);
    }

    @PutMapping("/{id}")
    public WalletResponse update(@PathVariable UUID id, @Valid @RequestBody WalletRequest request) {
        return walletService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        walletService.delete(id);
    }
}
