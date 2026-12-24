package com.paraizo.gerenciado_financeiro.controllers;

import com.paraizo.gerenciado_financeiro.domain.transaction.ChangeScope;
import com.paraizo.gerenciado_financeiro.domain.transaction.TransactionType;
import com.paraizo.gerenciado_financeiro.dto.TransactionDtos.TransactionRequest;
import com.paraizo.gerenciado_financeiro.dto.TransactionDtos.TransactionResponse;
import com.paraizo.gerenciado_financeiro.services.TransactionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionService transactionService;

    @GetMapping
    public List<TransactionResponse> list(
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) UUID walletId,
            @RequestParam(required = false) String search) {
        return transactionService.list(month, new TransactionService.Filter(type, categoryId, walletId, search));
    }

    /** Retorna todas as transacoes criadas (mais de uma em parcelamentos/recorrencias). */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public List<TransactionResponse> create(@Valid @RequestBody TransactionRequest request) {
        return transactionService.create(request);
    }

    @PutMapping("/{id}")
    public TransactionResponse update(@PathVariable UUID id, @Valid @RequestBody TransactionRequest request,
                                      @RequestParam(defaultValue = "SINGLE") ChangeScope scope) {
        return transactionService.update(id, request, scope);
    }

    @DeleteMapping("/{id}")
    public Map<String, Integer> delete(@PathVariable UUID id,
                                       @RequestParam(defaultValue = "SINGLE") ChangeScope scope) {
        return Map.of("deleted", transactionService.delete(id, scope));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        // BOM para o Excel reconhecer UTF-8 (acentos)
        byte[] body = ("﻿" + transactionService.exportCsv(month)).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"transacoes-" + month + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }
}
