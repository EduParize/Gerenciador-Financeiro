package com.paraizo.gerenciado_financeiro.controllers;

import com.paraizo.gerenciado_financeiro.dto.GoalDtos.GoalMovementRequest;
import com.paraizo.gerenciado_financeiro.dto.GoalDtos.GoalRequest;
import com.paraizo.gerenciado_financeiro.dto.GoalDtos.GoalResponse;
import com.paraizo.gerenciado_financeiro.services.GoalService;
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
@RequestMapping("/goals")
@RequiredArgsConstructor
public class GoalController {

    private final GoalService goalService;

    @GetMapping
    public List<GoalResponse> list() {
        return goalService.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GoalResponse create(@Valid @RequestBody GoalRequest request) {
        return goalService.create(request);
    }

    @PutMapping("/{id}")
    public GoalResponse update(@PathVariable UUID id, @Valid @RequestBody GoalRequest request) {
        return goalService.update(id, request);
    }

    /** Guarda (valor positivo) ou retira (negativo) dinheiro da meta. */
    @PostMapping("/{id}/movements")
    public GoalResponse move(@PathVariable UUID id, @Valid @RequestBody GoalMovementRequest request) {
        return goalService.move(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        goalService.delete(id);
    }
}
