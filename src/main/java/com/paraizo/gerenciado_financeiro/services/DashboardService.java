package com.paraizo.gerenciado_financeiro.services;

import com.paraizo.gerenciado_financeiro.domain.category.Category;
import com.paraizo.gerenciado_financeiro.domain.transaction.Transaction;
import com.paraizo.gerenciado_financeiro.domain.transaction.TransactionType;
import com.paraizo.gerenciado_financeiro.dto.CategoryDtos.CategoryResponse;
import com.paraizo.gerenciado_financeiro.dto.DashboardResponse;
import com.paraizo.gerenciado_financeiro.dto.DashboardResponse.CategoryShare;
import com.paraizo.gerenciado_financeiro.dto.DashboardResponse.MonthTotals;
import com.paraizo.gerenciado_financeiro.dto.TransactionDtos.TransactionResponse;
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
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DashboardService {

    static final int HISTORY_MONTHS = 6;
    static final int MIN_DAYS_FOR_PROJECTION = 7;

    private final TransactionRepository transactionRepository;
    private final WalletRepository walletRepository;
    private final WalletService walletService;
    private final BudgetService budgetService;
    private final Clock clock;
    private final RecurrenceService recurrenceService;
    private final PiggyBankService piggyBankService;

    @Transactional
    public DashboardResponse summary(YearMonth month) {
        recurrenceService.generateUntil(month);
        BigDecimal savedBalance = piggyBankService.totalBalance(piggyBankService.syncYields());
        YearMonth firstHistoryMonth = month.minusMonths(HISTORY_MONTHS - 1L);
        List<Transaction> historyTransactions =
                transactionRepository.findAllInPeriod(firstHistoryMonth.atDay(1), month.atEndOfMonth());
        List<Transaction> monthTransactions = historyTransactions.stream()
                .filter(t -> YearMonth.from(t.getDate()).equals(month))
                .toList();

        BigDecimal income = sum(monthTransactions, TransactionType.INCOME);
        BigDecimal expense = sum(monthTransactions, TransactionType.EXPENSE);

        List<MonthTotals> history = history(firstHistoryMonth, historyTransactions);
        BigDecimal previousExpense = history.get(history.size() - 2).expense();

        LocalDate today = LocalDate.now(clock);
        YearMonth currentMonth = YearMonth.from(today);
        BigDecimal dailyAverage = null;
        BigDecimal projected = null;
        if (!month.isAfter(currentMonth)) {
            boolean isCurrent = month.equals(currentMonth);
            int daysElapsed = isCurrent ? today.getDayOfMonth() : month.lengthOfMonth();
            // lancamentos com data futura (parcelas, contas agendadas) ja estao em "expense",
            // mas ainda nao aconteceram: a media e a projecao usam so o gasto ate hoje.
            BigDecimal spentUntilToday = monthTransactions.stream()
                    .filter(t -> t.getType() == TransactionType.EXPENSE && !t.getDate().isAfter(today))
                    .map(Transaction::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            dailyAverage = spentUntilToday.divide(BigDecimal.valueOf(daysElapsed), 2, RoundingMode.HALF_UP);
            // com poucos dias, uma compra grande no inicio do mes distorce demais a extrapolacao
            if (isCurrent && daysElapsed >= MIN_DAYS_FOR_PROJECTION) {
                BigDecimal scheduled = expense.subtract(spentUntilToday);
                projected = spentUntilToday
                        .divide(BigDecimal.valueOf(daysElapsed), 6, RoundingMode.HALF_UP)
                        .multiply(BigDecimal.valueOf(month.lengthOfMonth()))
                        .add(scheduled)
                        .setScale(2, RoundingMode.HALF_UP);
            }
        }

        BigDecimal totalBalance = walletRepository.findAll().stream()
                .map(walletService::balance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<TransactionResponse> largestExpenses = monthTransactions.stream()
                .filter(t -> t.getType() == TransactionType.EXPENSE)
                .sorted(Comparator.comparing(Transaction::getAmount).reversed())
                .limit(5)
                .map(TransactionResponse::from)
                .toList();

        return new DashboardResponse(
                month,
                Money.money(income),
                Money.money(expense),
                Money.money(income.subtract(expense)),
                Money.percentage(expense, income),
                Money.money(previousExpense),
                dailyAverage,
                projected,
                Money.money(totalBalance),
                Money.money(savedBalance),
                shares(monthTransactions, TransactionType.EXPENSE, expense),
                shares(monthTransactions, TransactionType.INCOME, income),
                history,
                budgetService.list(month, monthTransactions),
                largestExpenses);
    }

    private static BigDecimal sum(List<Transaction> transactions, TransactionType type) {
        return transactions.stream()
                .filter(t -> t.getType() == type)
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Total por categoria, do maior para o menor, com a fatia de cada uma no total do tipo. */
    private static List<CategoryShare> shares(List<Transaction> transactions, TransactionType type, BigDecimal total) {
        Map<UUID, List<Transaction>> byCategory = transactions.stream()
                .filter(t -> t.getType() == type)
                .collect(Collectors.groupingBy(t -> t.getCategory().getId()));
        return byCategory.values().stream()
                .map(group -> {
                    Category category = group.get(0).getCategory();
                    BigDecimal categoryTotal = group.stream()
                            .map(Transaction::getAmount)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    return new CategoryShare(CategoryResponse.from(category), Money.money(categoryTotal),
                            Money.percentage(categoryTotal, total), group.size());
                })
                .sorted(Comparator.comparing(CategoryShare::total).reversed())
                .toList();
    }

    private static List<MonthTotals> history(YearMonth first, List<Transaction> transactions) {
        Map<YearMonth, List<Transaction>> byMonth = new LinkedHashMap<>();
        for (int i = 0; i < HISTORY_MONTHS; i++) {
            byMonth.put(first.plusMonths(i), new ArrayList<>());
        }
        transactions.forEach(t -> byMonth.get(YearMonth.from(t.getDate())).add(t));
        return byMonth.entrySet().stream()
                .map(e -> new MonthTotals(e.getKey(),
                        Money.money(sum(e.getValue(), TransactionType.INCOME)),
                        Money.money(sum(e.getValue(), TransactionType.EXPENSE))))
                .toList();
    }
}
