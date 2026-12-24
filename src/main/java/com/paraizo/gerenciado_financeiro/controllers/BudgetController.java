package com.paraizo.gerenciado_financeiro.controllers;

import com.paraizo.gerenciado_financeiro.dto.BudgetDtos.BudgetRequest;
import com.paraizo.gerenciado_financeiro.dto.BudgetDtos.BudgetResponse;
import com.paraizo.gerenciado_financeiro.services.BudgetService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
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

import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/budgets")
@RequiredArgsConstructor
public class BudgetController {

    private final BudgetService budgetService;

    @GetMapping
    public List<BudgetResponse> list(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return budgetService.list(month);
    }

    /** Cria ou atualiza o limite da categoria no mes. */
    @PutMapping
    public BudgetResponse save(@Valid @RequestBody BudgetRequest request) {
        return budgetService.save(request);
    }

    @PostMapping("/copy-previous")
    public List<BudgetResponse> copyPrevious(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return budgetService.copyFromPreviousMonth(month);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        budgetService.delete(id);
    }
}
