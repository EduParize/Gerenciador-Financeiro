package com.paraizo.gerenciado_financeiro.services;

import com.paraizo.gerenciado_financeiro.domain.transaction.TransactionType;
import com.paraizo.gerenciado_financeiro.domain.wallet.Wallet;
import com.paraizo.gerenciado_financeiro.dto.WalletDtos.WalletRequest;
import com.paraizo.gerenciado_financeiro.dto.WalletDtos.WalletResponse;
import com.paraizo.gerenciado_financeiro.exceptions.BusinessException;
import com.paraizo.gerenciado_financeiro.exceptions.NotFoundException;
import com.paraizo.gerenciado_financeiro.repositories.PiggyBankMovementRepository;
import com.paraizo.gerenciado_financeiro.repositories.PiggyBankRepository;
import com.paraizo.gerenciado_financeiro.repositories.RecurrenceRepository;
import com.paraizo.gerenciado_financeiro.repositories.TransactionRepository;
import com.paraizo.gerenciado_financeiro.repositories.WalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WalletService {

    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final Clock clock;
    private final RecurrenceService recurrenceService;
    private final RecurrenceRepository recurrenceRepository;
    private final PiggyBankService piggyBankService;
    private final PiggyBankRepository piggyBankRepository;
    private final PiggyBankMovementRepository movementRepository;

    /** Saldos contam ate hoje, entao os fixos precisam estar gerados ate o mes atual. */
    @Transactional
    public List<WalletResponse> list() {
        recurrenceService.generateUntil(YearMonth.now(clock));
        piggyBankService.syncYields();
        return walletRepository.findAll(Sort.by("name")).stream().map(this::toResponse).toList();
    }

    public Wallet get(UUID id) {
        return walletRepository.findById(id).orElseThrow(() -> new NotFoundException("Conta não encontrada"));
    }

    public WalletResponse create(WalletRequest request) {
        Wallet wallet = new Wallet();
        apply(wallet, request);
        return toResponse(walletRepository.save(wallet));
    }

    @Transactional
    public WalletResponse update(UUID id, WalletRequest request) {
        Wallet wallet = get(id);
        apply(wallet, request);
        return toResponse(wallet);
    }

    @Transactional
    public void delete(UUID id) {
        Wallet wallet = get(id);
        if (transactionRepository.existsByWalletId(id) || recurrenceRepository.existsByWalletId(id)
                || piggyBankRepository.existsByWalletId(id)) {
            throw new BusinessException("Esta conta tem transações, lançamentos fixos ou cofrinhos. Apague-os antes.");
        }
        walletRepository.delete(wallet);
    }

    /**
     * Saldo livre ate hoje: lancamentos futuros (parcelas a vencer) nao entram, e o dinheiro guardado
     * em cofrinhos ("tirar da conta") sai daqui. Rendimentos ficam no cofrinho, nao na conta.
     */
    public BigDecimal balance(Wallet wallet) {
        LocalDate today = LocalDate.now(clock);
        BigDecimal income = transactionRepository.sumByWalletAndType(wallet.getId(), TransactionType.INCOME, today);
        BigDecimal expense = transactionRepository.sumByWalletAndType(wallet.getId(), TransactionType.EXPENSE, today);
        BigDecimal saved = movementRepository.netMovedFromWallet(wallet.getId(), today);
        return Money.money(wallet.getInitialBalance().add(income).subtract(expense).subtract(saved));
    }

    private WalletResponse toResponse(Wallet wallet) {
        return new WalletResponse(wallet.getId(), wallet.getName(), wallet.getDescription(),
                wallet.getInitialBalance(), balance(wallet));
    }

    private void apply(Wallet wallet, WalletRequest request) {
        wallet.setName(request.name().trim());
        wallet.setDescription(request.description());
        wallet.setInitialBalance(Money.money(request.initialBalance()));
    }
}
