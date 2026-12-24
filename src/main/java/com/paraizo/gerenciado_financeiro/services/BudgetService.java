package com.paraizo.gerenciado_financeiro.services;

import com.paraizo.gerenciado_financeiro.domain.budget.Budget;
import com.paraizo.gerenciado_financeiro.domain.category.Category;
import com.paraizo.gerenciado_financeiro.domain.transaction.Transaction;
import com.paraizo.gerenciado_financeiro.domain.transaction.TransactionType;
import com.paraizo.gerenciado_financeiro.dto.BudgetDtos.BudgetRequest;
import com.paraizo.gerenciado_financeiro.dto.BudgetDtos.BudgetResponse;
import com.paraizo.gerenciado_financeiro.dto.CategoryDtos.CategoryResponse;
import com.paraizo.gerenciado_financeiro.exceptions.BusinessException;
import com.paraizo.gerenciado_financeiro.exceptions.NotFoundException;
import com.paraizo.gerenciado_financeiro.repositories.BudgetRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final CategoryService categoryService;
    private final TransactionService transactionService;

    @Transactional
    public List<BudgetResponse> list(YearMonth month) {
        return list(month, transactionService.findInMonth(month));
    }

    /** Variante para quem ja carregou as transacoes do mes (dashboard). */
    List<BudgetResponse> list(YearMonth month, List<Transaction> monthTransactions) {
        Map<UUID, BigDecimal> spentByCategory = monthTransactions.stream()
                .filter(t -> t.getType() == TransactionType.EXPENSE)
                .collect(Collectors.groupingBy(t -> t.getCategory().getId(),
                        Collectors.reducing(BigDecimal.ZERO, Transaction::getAmount, BigDecimal::add)));

        return budgetRepository.findAllByYearAndMonth(month.getYear(), month.getMonthValue()).stream()
                .map(b -> toResponse(b, spentByCategory.getOrDefault(b.getCategory().getId(), BigDecimal.ZERO)))
                .sorted(Comparator.comparing(BudgetResponse::percentage).reversed())
                .toList();
    }

    /** Upsert: se ja existe orcamento para a categoria no mes, atualiza o limite. */
    @Transactional
    public BudgetResponse save(BudgetRequest request) {
        Category category = categoryService.get(request.categoryId());
        if (category.getType() != TransactionType.EXPENSE) {
            throw new BusinessException("Orçamentos só podem ser definidos para categorias de saída");
        }
        Budget budget = budgetRepository.findByCategoryIdAndYearAndMonth(
                        category.getId(), request.month().getYear(), request.month().getMonthValue())
                .orElseGet(Budget::new);
        budget.setCategory(category);
        budget.setPeriod(request.month());
        budget.setLimitAmount(Money.money(request.limitAmount()));
        budgetRepository.save(budget);
        return list(request.month()).stream()
                .filter(r -> r.id().equals(budget.getId()))
                .findFirst()
                .orElseThrow();
    }

    /** Copia os limites do mes anterior que ainda nao existem no mes informado. */
    @Transactional
    public List<BudgetResponse> copyFromPreviousMonth(YearMonth month) {
        YearMonth previous = month.minusMonths(1);
        for (Budget source : budgetRepository.findAllByYearAndMonth(previous.getYear(), previous.getMonthValue())) {
            boolean exists = budgetRepository.findByCategoryIdAndYearAndMonth(
                    source.getCategory().getId(), month.getYear(), month.getMonthValue()).isPresent();
            if (!exists) {
                Budget copy = new Budget();
                copy.setCategory(source.getCategory());
                copy.setPeriod(month);
                copy.setLimitAmount(source.getLimitAmount());
                budgetRepository.save(copy);
            }
        }
        return list(month);
    }

    public void delete(UUID id) {
        Budget budget = budgetRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Orçamento não encontrado"));
        budgetRepository.delete(budget);
    }

    private BudgetResponse toResponse(Budget b, BigDecimal spent) {
        BigDecimal spentMoney = Money.money(spent);
        return new BudgetResponse(b.getId(), CategoryResponse.from(b.getCategory()), b.getPeriod(),
                b.getLimitAmount(), spentMoney, b.getLimitAmount().subtract(spentMoney),
                Money.percentage(spentMoney, b.getLimitAmount()));
    }
}
