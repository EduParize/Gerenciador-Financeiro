package com.paraizo.gerenciado_financeiro.services;

import com.paraizo.gerenciado_financeiro.domain.category.Category;
import com.paraizo.gerenciado_financeiro.domain.piggybank.MovementKind;
import com.paraizo.gerenciado_financeiro.domain.piggybank.PiggyBank;
import com.paraizo.gerenciado_financeiro.domain.piggybank.PiggyBankMovement;
import com.paraizo.gerenciado_financeiro.domain.piggybank.RatePeriod;
import com.paraizo.gerenciado_financeiro.domain.transaction.Transaction;
import com.paraizo.gerenciado_financeiro.domain.transaction.TransactionType;
import com.paraizo.gerenciado_financeiro.domain.wallet.Wallet;
import com.paraizo.gerenciado_financeiro.dto.PiggyBankDtos.CdiResponse;
import com.paraizo.gerenciado_financeiro.dto.PiggyBankDtos.MovementRequest;
import com.paraizo.gerenciado_financeiro.dto.PiggyBankDtos.MovementResponse;
import com.paraizo.gerenciado_financeiro.dto.PiggyBankDtos.PiggyBankRequest;
import com.paraizo.gerenciado_financeiro.dto.PiggyBankDtos.PiggyBankResponse;
import com.paraizo.gerenciado_financeiro.dto.PiggyBankDtos.PiggyBanksOverview;
import com.paraizo.gerenciado_financeiro.exceptions.BusinessException;
import com.paraizo.gerenciado_financeiro.exceptions.NotFoundException;
import com.paraizo.gerenciado_financeiro.repositories.CategoryRepository;
import com.paraizo.gerenciado_financeiro.repositories.PiggyBankMovementRepository;
import com.paraizo.gerenciado_financeiro.repositories.PiggyBankRepository;
import com.paraizo.gerenciado_financeiro.repositories.TransactionRepository;
import com.paraizo.gerenciado_financeiro.repositories.WalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Cofrinhos que rendem % do CDI. O rendimento de cada mes vira uma transacao de ENTRADA automatica
 * (categoria "Rendimentos"), recalculada a cada leitura por {@link #syncYields()}: assim um deposito
 * com data passada, uma taxa do CDI que chegou depois ou um resgate ajustam os meses afetados.
 * Depende so de repositorios para poder ser chamado de qualquer servico sem ciclo.
 */
@Service
@RequiredArgsConstructor
public class PiggyBankService {

    static final String YIELD_CATEGORY = "Rendimentos";
    private static final int YIELD_COLOR_SLOT = 2;

    private final PiggyBankRepository piggyBankRepository;
    private final PiggyBankMovementRepository movementRepository;
    private final TransactionRepository transactionRepository;
    private final CategoryRepository categoryRepository;
    private final WalletRepository walletRepository;
    private final CdiService cdiService;
    private final Clock clock;

    /** Recalcula os rendimentos de todos os cofrinhos e grava as entradas automaticas. */
    @Transactional
    public Map<UUID, YieldCalculator.Result> syncYields() {
        List<PiggyBank> all = piggyBankRepository.findAll();
        Map<UUID, List<PiggyBankMovement>> movements = new LinkedHashMap<>();
        LocalDate earliest = null;
        for (PiggyBank pb : all) {
            List<PiggyBankMovement> list = movementRepository.findAllByPiggyBankIdOrderByDateAscCreatedAtAsc(pb.getId());
            movements.put(pb.getId(), list);
            if (!list.isEmpty() && (earliest == null || list.get(0).getDate().isBefore(earliest))) {
                earliest = list.get(0).getDate();
            }
        }
        Map<UUID, YieldCalculator.Result> results = new LinkedHashMap<>();
        if (earliest == null) {
            all.forEach(pb -> results.put(pb.getId(), YieldCalculator.Result.empty()));
            removeOrphanYields(all);
            return results;
        }
        LocalDate today = LocalDate.now(clock);
        CdiService.Rates rates = cdiService.ratesFrom(earliest);
        for (PiggyBank pb : all) {
            YieldCalculator.Result result = YieldCalculator.compute(pb, movements.get(pb.getId()), rates, today);
            results.put(pb.getId(), result);
            writeYieldTransactions(pb, result, today);
        }
        return results;
    }

    @Transactional
    public PiggyBanksOverview overview() {
        Map<UUID, YieldCalculator.Result> results = syncYields();
        CdiService.CdiInfo cdi = cdiService.current();
        YearMonth month = YearMonth.now(clock);
        List<PiggyBankResponse> items = piggyBankRepository.findAll().stream()
                .map(pb -> toResponse(pb, results.get(pb.getId()), cdi, month))
                .sorted(Comparator.comparing(PiggyBankResponse::balance).reversed())
                .toList();
        return new PiggyBanksOverview(
                new CdiResponse(cdi.annualRate(), cdi.dailyRate(), cdi.date(), cdi.estimated()),
                sum(items, PiggyBankResponse::balance),
                sum(items, PiggyBankResponse::totalYield),
                sum(items, PiggyBankResponse::yieldThisMonth),
                items);
    }

    /** Total guardado em cofrinhos, para o patrimonio do dashboard. Espera {@link #syncYields()} ja chamado. */
    public BigDecimal totalBalance(Map<UUID, YieldCalculator.Result> results) {
        return results.values().stream().map(YieldCalculator.Result::balance).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Transactional
    public PiggyBankResponse create(PiggyBankRequest request) {
        LocalDate today = LocalDate.now(clock);
        LocalDate start = request.initialDate() == null ? today : request.initialDate();
        if (start.isAfter(today)) {
            throw new BusinessException("A data do valor inicial não pode ser no futuro");
        }
        PiggyBank pb = new PiggyBank();
        apply(pb, request);
        pb.getRates().add(new RatePeriod(start, request.cdiPercentage()));
        piggyBankRepository.save(pb);
        if (request.initialAmount() != null && request.initialAmount().signum() > 0) {
            saveMovement(pb, MovementKind.DEPOSIT, request.initialAmount(), start, Boolean.TRUE.equals(request.fromWallet()));
        }
        return single(pb);
    }

    /** Mudar o percentual do CDI vale de hoje em diante; o rendimento passado nao muda. */
    @Transactional
    public PiggyBankResponse update(UUID id, PiggyBankRequest request) {
        PiggyBank pb = get(id);
        apply(pb, request);
        pb.changePercentage(request.cdiPercentage(), LocalDate.now(clock));
        return single(pb);
    }

    /** Apaga o cofrinho, as movimentacoes e as entradas de rendimento que ele gerou. */
    @Transactional
    public void delete(UUID id) {
        PiggyBank pb = get(id);
        transactionRepository.deleteAll(transactionRepository.findAllByPiggyBankId(id));
        movementRepository.deleteAll(movementRepository.findAllByPiggyBankIdOrderByDateAscCreatedAtAsc(id));
        transactionRepository.flush();
        piggyBankRepository.delete(pb);
    }

    @Transactional(readOnly = true)
    public List<MovementResponse> movements(UUID id) {
        get(id);
        return movementRepository.findAllByPiggyBankIdOrderByDateDescCreatedAtDesc(id).stream()
                .map(MovementResponse::from).toList();
    }

    @Transactional
    public PiggyBankResponse addMovement(UUID id, MovementRequest request) {
        PiggyBank pb = get(id);
        if (request.date().isAfter(LocalDate.now(clock))) {
            throw new BusinessException("A data não pode ser no futuro");
        }
        PiggyBankMovement m = newMovement(pb, request.kind(), request.amount(), request.date(), request.fromWallet());
        List<PiggyBankMovement> after = new ArrayList<>(movementRepository.findAllByPiggyBankIdOrderByDateAscCreatedAtAsc(id));
        after.add(m);
        after.sort(Comparator.comparing(PiggyBankMovement::getDate)); // estavel: o novo fica por ultimo no dia
        ensureNeverNegative(pb, after, "Saldo insuficiente no cofrinho para esse resgate");
        movementRepository.save(m);
        return single(pb);
    }

    @Transactional
    public PiggyBankResponse deleteMovement(UUID id, UUID movementId) {
        PiggyBank pb = get(id);
        PiggyBankMovement m = movementRepository.findById(movementId)
                .filter(x -> x.getPiggyBank().getId().equals(id))
                .orElseThrow(() -> new NotFoundException("Movimentação não encontrada"));
        List<PiggyBankMovement> after = new ArrayList<>(movementRepository.findAllByPiggyBankIdOrderByDateAscCreatedAtAsc(id));
        after.removeIf(x -> x.getId().equals(movementId));
        ensureNeverNegative(pb, after, "Sem esse depósito, o saldo do cofrinho ficaria negativo. Apague o resgate antes.");
        movementRepository.delete(m);
        return single(pb);
    }

    public PiggyBank get(UUID id) {
        return piggyBankRepository.findById(id).orElseThrow(() -> new NotFoundException("Cofrinho não encontrado"));
    }

    private void saveMovement(PiggyBank pb, MovementKind kind, BigDecimal amount, LocalDate date, boolean fromWallet) {
        movementRepository.save(newMovement(pb, kind, amount, date, fromWallet));
    }

    private static PiggyBankMovement newMovement(PiggyBank pb, MovementKind kind, BigDecimal amount, LocalDate date,
                                                 boolean fromWallet) {
        PiggyBankMovement m = new PiggyBankMovement();
        m.setPiggyBank(pb);
        m.setKind(kind);
        m.setAmount(Money.money(amount));
        m.setDate(date);
        m.setAffectsWallet(fromWallet);
        return m;
    }

    /**
     * Confere, antes de gravar, que com as movimentacoes {@code list} o saldo nunca fica negativo
     * (resgate maior que o guardado + rendimento ate aquela data).
     */
    private void ensureNeverNegative(PiggyBank pb, List<PiggyBankMovement> list, String message) {
        if (list.isEmpty()) {
            return;
        }
        CdiService.Rates rates = cdiService.ratesFrom(list.get(0).getDate());
        YieldCalculator.Result result = YieldCalculator.compute(pb, list, rates, LocalDate.now(clock));
        // o rendimento entra no saldo, entao o minimo e conferido com 1 centavo de tolerancia
        if (result.minBalance().compareTo(new BigDecimal("-0.01")) < 0 || result.balance().signum() < 0) {
            throw new BusinessException(message);
        }
    }

    private PiggyBankResponse single(PiggyBank pb) {
        Map<UUID, YieldCalculator.Result> results = syncYields();
        return toResponse(pb, results.get(pb.getId()), cdiService.current(), YearMonth.now(clock));
    }

    private PiggyBankResponse toResponse(PiggyBank pb, YieldCalculator.Result r, CdiService.CdiInfo cdi, YearMonth month) {
        BigDecimal pct = pb.currentPercentage();
        BigDecimal effective = YieldCalculator.effectiveAnnualRate(cdi.dailyRate(), pct);
        BigDecimal projected = r.balance().multiply(BigDecimal.ONE.add(effective.movePointLeft(2)))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal target = pb.getTargetAmount();
        LocalDate since = movementRepository.findAllByPiggyBankIdOrderByDateAscCreatedAtAsc(pb.getId()).stream()
                .findFirst().map(PiggyBankMovement::getDate).orElse(null);
        return new PiggyBankResponse(
                pb.getId(), pb.getName(), pb.getWallet().getId(), pb.getWallet().getName(), pb.getColorSlot(),
                pct, effective, target,
                target == null ? null : Money.percentage(r.balance(), target),
                r.balance(), r.invested(), r.totalYield(), r.yieldIn(month), projected,
                r.estimated() || cdi.estimated(), since);
    }

    /** Uma entrada por mes com rendimento; o mes corrente fica com a data de hoje (rendimento parcial). */
    private void writeYieldTransactions(PiggyBank pb, YieldCalculator.Result result, LocalDate today) {
        Map<String, Transaction> existing = transactionRepository.findAllByPiggyBankId(pb.getId()).stream()
                .collect(Collectors.toMap(Transaction::getYieldMonth, Function.identity()));
        YearMonth current = YearMonth.from(today);
        Category category = null;
        List<Transaction> toSave = new ArrayList<>();
        for (Map.Entry<YearMonth, BigDecimal> e : result.monthlyYield().entrySet()) {
            YearMonth month = e.getKey();
            Transaction t = existing.remove(month.toString());
            if (t == null) {
                if (category == null) {
                    category = yieldCategory();
                }
                t = new Transaction();
                t.setType(TransactionType.INCOME);
                t.setCategory(category);
                t.setPiggyBank(pb);
                t.setYieldMonth(month.toString());
                toSave.add(t);
            }
            LocalDate date = month.equals(current) ? today : month.atEndOfMonth();
            String description = "Rendimento · " + pb.getName();
            // so atribui se mudou, para nao gerar UPDATE a cada leitura
            if (!date.equals(t.getDate())) t.setDate(date);
            if (t.getAmount() == null || t.getAmount().compareTo(e.getValue()) != 0) t.setAmount(e.getValue());
            if (!description.equals(t.getDescription())) t.setDescription(description);
            if (t.getWallet() == null || !t.getWallet().getId().equals(pb.getWallet().getId())) t.setWallet(pb.getWallet());
        }
        transactionRepository.saveAll(toSave);
        // meses que deixaram de ter rendimento (deposito apagado, por exemplo)
        transactionRepository.deleteAll(existing.values());
    }

    private void removeOrphanYields(List<PiggyBank> all) {
        for (PiggyBank pb : all) {
            List<Transaction> rows = transactionRepository.findAllByPiggyBankId(pb.getId());
            if (!rows.isEmpty()) {
                transactionRepository.deleteAll(rows);
            }
        }
    }

    private Category yieldCategory() {
        return categoryRepository.findFirstByNameIgnoreCaseAndType(YIELD_CATEGORY, TransactionType.INCOME)
                .orElseGet(() -> categoryRepository.save(
                        new Category((UUID) null, YIELD_CATEGORY, TransactionType.INCOME, YIELD_COLOR_SLOT)));
    }

    private void apply(PiggyBank pb, PiggyBankRequest request) {
        Wallet wallet = walletRepository.findById(request.walletId())
                .orElseThrow(() -> new NotFoundException("Conta não encontrada"));
        pb.setName(request.name().trim());
        pb.setWallet(wallet);
        pb.setColorSlot(request.colorSlot());
        pb.setTargetAmount(request.targetAmount() == null ? null : Money.money(request.targetAmount()));
    }

    private static BigDecimal sum(List<PiggyBankResponse> items, Function<PiggyBankResponse, BigDecimal> field) {
        return items.stream().map(field).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
    }
}
