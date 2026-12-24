package com.paraizo.gerenciado_financeiro.dto;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/**
 * Resumo do mes para o dashboard. Percentuais vao de 0 a 100 (com 1 casa decimal) e sao
 * nulos quando o denominador e zero.
 */
public record DashboardResponse(
        YearMonth month,
        BigDecimal income,
        BigDecimal expense,
        BigDecimal balance,
        /* saidas / entradas * 100: quanto da renda do mes ja foi gasto */
        BigDecimal spentPercentage,
        /* saidas do mes anterior, para comparacao */
        BigDecimal previousExpense,
        /* gasto ate hoje / dias corridos (nulo para meses futuros) */
        BigDecimal dailyAverageExpense,
        /* so no mes corrente, a partir do 7o dia: media diaria * dias do mes + lancamentos agendados */
        BigDecimal projectedExpense,
        /* saldo livre somado de todas as contas ate hoje (sem o que esta em cofrinhos) */
        BigDecimal totalBalance,
        /* total guardado nos cofrinhos (com rendimentos); patrimonio = totalBalance + savedBalance */
        BigDecimal savedBalance,
        List<CategoryShare> expensesByCategory,
        List<CategoryShare> incomesByCategory,
        List<MonthTotals> history,
        List<BudgetDtos.BudgetResponse> budgets,
        List<TransactionDtos.TransactionResponse> largestExpenses) {

    public record CategoryShare(CategoryDtos.CategoryResponse category, BigDecimal total,
                                BigDecimal percentage, long count) {
    }

    public record MonthTotals(YearMonth month, BigDecimal income, BigDecimal expense) {
    }
}
