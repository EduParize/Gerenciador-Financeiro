package com.paraizo.gerenciado_financeiro.controllers;

import com.paraizo.gerenciado_financeiro.dto.PiggyBankDtos.MovementRequest;
import com.paraizo.gerenciado_financeiro.dto.PiggyBankDtos.MovementResponse;
import com.paraizo.gerenciado_financeiro.dto.PiggyBankDtos.PiggyBankRequest;
import com.paraizo.gerenciado_financeiro.dto.PiggyBankDtos.PiggyBankResponse;
import com.paraizo.gerenciado_financeiro.dto.PiggyBankDtos.PiggyBanksOverview;
import com.paraizo.gerenciado_financeiro.services.PiggyBankService;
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

/** Cofrinhos que rendem % do CDI; o rendimento entra sozinho como transacao de entrada. */
@RestController
@RequestMapping("/piggy-banks")
@RequiredArgsConstructor
public class PiggyBankController {

    private final PiggyBankService piggyBankService;

    /** Cofrinhos, totais e o CDI atual. */
    @GetMapping
    public PiggyBanksOverview overview() {
        return piggyBankService.overview();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PiggyBankResponse create(@Valid @RequestBody PiggyBankRequest request) {
        return piggyBankService.create(request);
    }

    @PutMapping("/{id}")
    public PiggyBankResponse update(@PathVariable UUID id, @Valid @RequestBody PiggyBankRequest request) {
        return piggyBankService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        piggyBankService.delete(id);
    }

    @GetMapping("/{id}/movements")
    public List<MovementResponse> movements(@PathVariable UUID id) {
        return piggyBankService.movements(id);
    }

    /** Guardar (DEPOSIT) ou resgatar (WITHDRAWAL). */
    @PostMapping("/{id}/movements")
    @ResponseStatus(HttpStatus.CREATED)
    public PiggyBankResponse addMovement(@PathVariable UUID id, @Valid @RequestBody MovementRequest request) {
        return piggyBankService.addMovement(id, request);
    }

    @DeleteMapping("/{id}/movements/{movementId}")
    public PiggyBankResponse deleteMovement(@PathVariable UUID id, @PathVariable UUID movementId) {
        return piggyBankService.deleteMovement(id, movementId);
    }
}
