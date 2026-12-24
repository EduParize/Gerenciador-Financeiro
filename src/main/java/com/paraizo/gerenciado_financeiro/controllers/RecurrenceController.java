package com.paraizo.gerenciado_financeiro.controllers;

import com.paraizo.gerenciado_financeiro.dto.RecurrenceDtos.RecurrenceRequest;
import com.paraizo.gerenciado_financeiro.dto.RecurrenceDtos.RecurrenceResponse;
import com.paraizo.gerenciado_financeiro.services.RecurrenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Lancamentos fixos sem fim (criados via POST /transactions com repeatMode FIXED). */
@RestController
@RequestMapping("/recurrences")
@RequiredArgsConstructor
public class RecurrenceController {

    private final RecurrenceService recurrenceService;

    @GetMapping
    public List<RecurrenceResponse> list() {
        return recurrenceService.list();
    }

    /** Altera o fixo e os lancamentos de hoje em diante. */
    @PutMapping("/{id}")
    public RecurrenceResponse update(@PathVariable UUID id, @Valid @RequestBody RecurrenceRequest request) {
        return recurrenceService.update(id, request);
    }

    /** Encerra hoje: mantem o historico e apaga os lancamentos futuros. */
    @PostMapping("/{id}/stop")
    public RecurrenceResponse stop(@PathVariable UUID id) {
        return recurrenceService.stop(id);
    }

    /** Apaga o fixo e todos os lancamentos gerados, inclusive os passados. */
    @DeleteMapping("/{id}")
    public Map<String, Integer> delete(@PathVariable UUID id) {
        return Map.of("deleted", recurrenceService.delete(recurrenceService.get(id)));
    }
}
