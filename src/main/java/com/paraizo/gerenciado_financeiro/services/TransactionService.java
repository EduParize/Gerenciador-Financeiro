package com.paraizo.gerenciado_financeiro.services;

import com.paraizo.gerenciado_financeiro.domain.category.Category;
import com.paraizo.gerenciado_financeiro.domain.recurrence.Recurrence;
import com.paraizo.gerenciado_financeiro.domain.transaction.ChangeScope;
import com.paraizo.gerenciado_financeiro.domain.transaction.RepeatMode;
import com.paraizo.gerenciado_financeiro.domain.transaction.Transaction;
import com.paraizo.gerenciado_financeiro.domain.transaction.TransactionType;
import com.paraizo.gerenciado_financeiro.domain.wallet.Wallet;
import com.paraizo.gerenciado_financeiro.dto.TransactionDtos.TransactionRequest;
import com.paraizo.gerenciado_financeiro.dto.TransactionDtos.TransactionResponse;
import com.paraizo.gerenciado_financeiro.exceptions.BusinessException;
import com.paraizo.gerenciado_financeiro.exceptions.NotFoundException;
import com.paraizo.gerenciado_financeiro.repositories.RecurrenceRepository;
import com.paraizo.gerenciado_financeiro.repositories.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final CategoryService categoryService;
    private final WalletService walletService;
    private final RecurrenceService recurrenceService;
    private final RecurrenceRepository recurrenceRepository;
    private final PiggyBankService piggyBankService;

    public record Filter(TransactionType type, UUID categoryId, UUID walletId, String search) {
    }

    @Transactional
    public List<TransactionResponse> list(YearMonth month, Filter filter) {
        String search = filter.search() == null ? "" : filter.search().trim().toLowerCase(Locale.ROOT);
        return findInMonth(month).stream()
                .filter(t -> filter.type() == null || t.getType() == filter.type())
                .filter(t -> filter.categoryId() == null || t.getCategory().getId().equals(filter.categoryId()))
                .filter(t -> filter.walletId() == null || t.getWallet().getId().equals(filter.walletId()))
                .filter(t -> search.isEmpty() || t.getDescription().toLowerCase(Locale.ROOT).contains(search))
                .map(TransactionResponse::from)
                .toList();
    }

    /** Transacoes do mes, ja com as ocorrencias dos fixos geradas. Precisa de transacao de escrita. */
    public List<Transaction> findInMonth(YearMonth month) {
        recurrenceService.generateUntil(month);
        piggyBankService.syncYields();
        return transactionRepository.findAllInPeriod(month.atDay(1), month.atEndOfMonth());
    }

    /**
     * Cria uma transacao, ou varias quando ha parcelamento/recorrencia. FIXED cria um lancamento fixo
     * sem fim e retorna as ocorrencias ja geradas (da data informada ate o mes atual).
     */
    @Transactional
    public List<TransactionResponse> create(TransactionRequest request) {
        Category category = categoryFor(request);
        Wallet wallet = walletService.get(request.walletId());

        RepeatMode mode = request.repeatMode() == null ? RepeatMode.NONE : request.repeatMode();
        if (mode == RepeatMode.FIXED) {
            return createFixed(request, category, wallet);
        }
        int count = mode == RepeatMode.NONE || request.repeatCount() == null ? 1 : request.repeatCount();
        if (count == 1) {
            mode = RepeatMode.NONE;
        }

        List<BigDecimal> amounts = mode == RepeatMode.INSTALLMENT
                ? splitInstallments(request.amount(), count)
                : java.util.Collections.nCopies(count, Money.money(request.amount()));
        UUID groupId = count > 1 ? UUID.randomUUID() : null;

        List<Transaction> created = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Transaction t = new Transaction();
            t.setType(request.type());
            t.setCategory(category);
            t.setWallet(wallet);
            // plusMonths ajusta o fim do mes (31/01 -> 28/02).
            t.setDate(request.date().plusMonths(i));
            t.setAmount(amounts.get(i));
            t.setGroupId(groupId);
            String description = request.description().trim();
            if (mode == RepeatMode.INSTALLMENT) {
                t.setInstallmentNumber(i + 1);
                t.setInstallmentTotal(count);
                description = description + " (" + (i + 1) + "/" + count + ")";
            }
            t.setDescription(description);
            created.add(t);
        }
        return transactionRepository.saveAll(created).stream().map(TransactionResponse::from).toList();
    }

    private List<TransactionResponse> createFixed(TransactionRequest request, Category category, Wallet wallet) {
        Recurrence r = new Recurrence();
        r.setType(request.type());
        r.setDescription(request.description().trim());
        r.setAmount(Money.money(request.amount()));
        r.setCategory(category);
        r.setWallet(wallet);
        r.setStartDate(request.date());
        recurrenceRepository.save(r);
        return recurrenceService.generateNew(r).stream().map(TransactionResponse::from).toList();
    }

    /**
     * SINGLE edita so esta transacao. FUTURE (apenas em fixos) altera o fixo e as ocorrencias desta
     * em diante; ALL altera o fixo e todas as ocorrencias. A data informada vale so para esta.
     */
    @Transactional
    public TransactionResponse update(UUID id, TransactionRequest request, ChangeScope scope) {
        Transaction t = editable(id);
        Category category = categoryFor(request);
        Wallet wallet = walletService.get(request.walletId());
        String description = request.description().trim();
        BigDecimal amount = Money.money(request.amount());

        if (scope != ChangeScope.SINGLE) {
            Recurrence r = t.getRecurrence();
            if (r == null) {
                throw new BusinessException("Só lançamentos fixos podem ser alterados em conjunto");
            }
            r.setType(request.type());
            r.setCategory(category);
            r.setWallet(wallet);
            r.setDescription(description);
            r.setAmount(amount);
            LocalDate from = scope == ChangeScope.ALL ? r.getStartDate() : t.getDate();
            for (Transaction other : transactionRepository.findAllByRecurrenceIdAndDateGreaterThanEqual(r.getId(), from)) {
                apply(other, request.type(), category, wallet, description, amount);
            }
        }
        apply(t, request.type(), category, wallet, description, amount);
        t.setDate(request.date());
        return TransactionResponse.from(t);
    }

    /**
     * SINGLE apaga so esta. FUTURE apaga esta e as seguintes do grupo; num fixo, tambem encerra o fixo.
     * ALL apaga o grupo todo, ou o fixo com todos os lancamentos. Retorna quantas foram apagadas.
     */
    @Transactional
    public int delete(UUID id, ChangeScope scope) {
        Transaction t = editable(id);
        Recurrence r = t.getRecurrence();
        if (r != null && scope == ChangeScope.FUTURE) {
            return recurrenceService.endBefore(r, t.getDate());
        }
        if (r != null && scope == ChangeScope.ALL) {
            return recurrenceService.delete(r);
        }
        if (t.getGroupId() != null && scope != ChangeScope.SINGLE) {
            List<Transaction> group = scope == ChangeScope.ALL
                    ? transactionRepository.findAllByGroupId(t.getGroupId())
                    : transactionRepository.findAllByGroupIdAndDateGreaterThanEqual(t.getGroupId(), t.getDate());
            transactionRepository.deleteAll(group);
            return group.size();
        }
        transactionRepository.delete(t);
        return 1;
    }

    @Transactional
    public String exportCsv(YearMonth month) {
        StringBuilder csv = new StringBuilder("data;tipo;descricao;categoria;conta;valor\n");
        for (Transaction t : findInMonth(month)) {
            csv.append(t.getDate()).append(';')
                    .append(t.getType() == TransactionType.INCOME ? "Entrada" : "Saída").append(';')
                    .append(csvField(t.getDescription())).append(';')
                    .append(csvField(t.getCategory().getName())).append(';')
                    .append(csvField(t.getWallet().getName())).append(';')
                    // virgula decimal para abrir direto no Excel em pt-BR
                    .append(t.getAmount().toPlainString().replace('.', ','))
                    .append('\n');
        }
        return csv.toString();
    }

    private static void apply(Transaction t, TransactionType type, Category category, Wallet wallet,
                              String description, BigDecimal amount) {
        t.setType(type);
        t.setCategory(category);
        t.setWallet(wallet);
        t.setDescription(description);
        t.setAmount(amount);
    }

    /** Rendimentos de cofrinho sao calculados pelo sistema: mude as movimentacoes do cofrinho. */
    private Transaction editable(UUID id) {
        Transaction t = get(id);
        if (t.getPiggyBank() != null) {
            throw new BusinessException("Rendimento de cofrinho é automático. Altere os depósitos e resgates do cofrinho.");
        }
        return t;
    }

    private Transaction get(UUID id) {
        return transactionRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Transação não encontrada"));
    }

    private Category categoryFor(TransactionRequest request) {
        Category category = categoryService.get(request.categoryId());
        if (category.getType() != request.type()) {
            throw new BusinessException("A categoria \"" + category.getName() + "\" não é do tipo "
                    + (request.type() == TransactionType.INCOME ? "entrada" : "saída"));
        }
        return category;
    }

    /** Divide o total em parcelas de centavos inteiros; a diferenca do arredondamento vai na 1a parcela. */
    static List<BigDecimal> splitInstallments(BigDecimal total, int count) {
        BigDecimal base = total.divide(BigDecimal.valueOf(count), 2, RoundingMode.DOWN);
        BigDecimal first = total.subtract(base.multiply(BigDecimal.valueOf(count - 1))).setScale(2, RoundingMode.HALF_UP);
        List<BigDecimal> parts = new ArrayList<>(count);
        parts.add(first);
        for (int i = 1; i < count; i++) {
            parts.add(base);
        }
        return parts;
    }

    private static String csvField(String value) {
        if (value.contains(";") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
