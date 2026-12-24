package com.paraizo.gerenciado_financeiro.services;

import com.paraizo.gerenciado_financeiro.domain.recurrence.Recurrence;
import com.paraizo.gerenciado_financeiro.domain.transaction.Transaction;
import com.paraizo.gerenciado_financeiro.domain.category.Category;
import com.paraizo.gerenciado_financeiro.domain.wallet.Wallet;
import com.paraizo.gerenciado_financeiro.dto.RecurrenceDtos.RecurrenceRequest;
import com.paraizo.gerenciado_financeiro.dto.RecurrenceDtos.RecurrenceResponse;
import com.paraizo.gerenciado_financeiro.exceptions.BusinessException;
import com.paraizo.gerenciado_financeiro.exceptions.NotFoundException;
import com.paraizo.gerenciado_financeiro.repositories.CategoryRepository;
import com.paraizo.gerenciado_financeiro.repositories.RecurrenceRepository;
import com.paraizo.gerenciado_financeiro.repositories.TransactionRepository;
import com.paraizo.gerenciado_financeiro.repositories.WalletRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Lancamentos fixos sem fim. As ocorrencias viram transacoes de verdade sob demanda: toda leitura
 * de um mes chama {@link #generateUntil} antes de consultar, entao o mes pedido (e o atual, para
 * saldos) sempre esta completo. Depende so de repositorios para poder ser injetado em qualquer servico.
 */
@Service
@RequiredArgsConstructor
public class RecurrenceService {

    /** Evita gerar milhares de linhas se alguem navegar para um mes muito distante. */
    private static final int MAX_MONTHS_AHEAD = 120;

    private final RecurrenceRepository recurrenceRepository;
    private final TransactionRepository transactionRepository;
    // repositorios (e nao os services) para nao criar ciclo com WalletService
    private final CategoryRepository categoryRepository;
    private final WalletRepository walletRepository;
    private final EntityManager entityManager;
    private final Clock clock;

    /** Gera as ocorrencias pendentes de todos os fixos ate o fim de {@code month} (no minimo ate o mes atual). */
    @Transactional
    public void generateUntil(YearMonth month) {
        LocalDate limit = limitFor(month);
        for (Recurrence r : recurrenceRepository.findAll()) {
            if (hasPending(r, limit)) {
                // trava e relê: outra requisicao pode ter gerado entre o findAll e aqui
                entityManager.refresh(r, LockModeType.PESSIMISTIC_WRITE);
                generate(r, limit);
            }
        }
    }

    /** Gera as ocorrencias de um fixo recem-criado e as retorna. */
    @Transactional
    public List<Transaction> generateNew(Recurrence r) {
        YearMonth start = YearMonth.from(r.getStartDate());
        return generate(r, limitFor(start));
    }

    @Transactional(readOnly = true)
    public List<RecurrenceResponse> list() {
        LocalDate today = LocalDate.now(clock);
        return recurrenceRepository.findAllWithDetails().stream()
                .map(r -> RecurrenceResponse.from(r, today))
                // ativos primeiro; dentro de cada grupo mantem tipo/descricao
                .sorted(Comparator.comparing(RecurrenceResponse::active).reversed())
                .toList();
    }

    public Recurrence get(UUID id) {
        return recurrenceRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Lançamento fixo não encontrado"));
    }

    /** Altera o modelo e os lancamentos de hoje em diante; os passados ficam como estao. */
    @Transactional
    public RecurrenceResponse update(UUID id, RecurrenceRequest request) {
        LocalDate today = LocalDate.now(clock);
        Recurrence r = get(id);
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new NotFoundException("Categoria não encontrada"));
        if (category.getType() != r.getType()) {
            throw new BusinessException("A categoria \"" + category.getName() + "\" não é do mesmo tipo do lançamento fixo");
        }
        Wallet wallet = walletRepository.findById(request.walletId())
                .orElseThrow(() -> new NotFoundException("Conta não encontrada"));
        r.setDescription(request.description().trim());
        r.setAmount(Money.money(request.amount()));
        r.setCategory(category);
        r.setWallet(wallet);
        for (Transaction t : transactionRepository.findAllByRecurrenceIdAndDateGreaterThanEqual(id, today)) {
            t.setDescription(r.getDescription());
            t.setAmount(r.getAmount());
            t.setCategory(category);
            t.setWallet(wallet);
        }
        return RecurrenceResponse.from(r, today);
    }

    /** Encerra o fixo hoje: o que ja aconteceu fica, os lancamentos futuros sao apagados. */
    @Transactional
    public RecurrenceResponse stop(UUID id) {
        LocalDate today = LocalDate.now(clock);
        Recurrence r = get(id);
        endBefore(r, today.plusDays(1));
        return RecurrenceResponse.from(r, today);
    }

    /** Faz o fixo terminar antes de {@code firstRemoved}, apagando os lancamentos dessa data em diante. */
    @Transactional
    public int endBefore(Recurrence r, LocalDate firstRemoved) {
        LocalDate newEnd = firstRemoved.minusDays(1);
        if (r.getEndDate() == null || r.getEndDate().isAfter(newEnd)) {
            r.setEndDate(newEnd);
        }
        List<Transaction> future = transactionRepository.findAllByRecurrenceIdAndDateGreaterThanEqual(r.getId(), firstRemoved);
        transactionRepository.deleteAll(future);
        return future.size();
    }

    /** Apaga o fixo e todos os lancamentos que ele gerou, inclusive os passados. */
    @Transactional
    public int delete(Recurrence r) {
        List<Transaction> all = transactionRepository.findAllByRecurrenceId(r.getId());
        transactionRepository.deleteAll(all);
        transactionRepository.flush();
        recurrenceRepository.delete(r);
        return all.size();
    }

    private List<Transaction> generate(Recurrence r, LocalDate limit) {
        List<Transaction> batch = new ArrayList<>();
        while (hasPending(r, limit)) {
            int seq = r.getGeneratedCount();
            batch.add(occurrence(r, seq));
            r.setGeneratedCount(seq + 1);
        }
        return transactionRepository.saveAll(batch);
    }

    private static boolean hasPending(Recurrence r, LocalDate limit) {
        LocalDate next = r.nextDate();
        return !next.isAfter(limit) && (r.getEndDate() == null || !next.isAfter(r.getEndDate()));
    }

    static Transaction occurrence(Recurrence r, int seq) {
        Transaction t = new Transaction();
        t.setType(r.getType());
        t.setDescription(r.getDescription());
        t.setAmount(r.getAmount());
        t.setCategory(r.getCategory());
        t.setWallet(r.getWallet());
        t.setDate(r.occurrenceDate(seq));
        t.setRecurrence(r);
        t.setRecurrenceSeq(seq);
        return t;
    }

    private LocalDate limitFor(YearMonth month) {
        YearMonth current = YearMonth.now(clock);
        YearMonth upTo = month.isBefore(current) ? current : month;
        YearMonth max = current.plusMonths(MAX_MONTHS_AHEAD);
        return (upTo.isAfter(max) ? max : upTo).atEndOfMonth();
    }
}
