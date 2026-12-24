package com.paraizo.gerenciado_financeiro.services;

import com.paraizo.gerenciado_financeiro.domain.piggybank.PiggyBank;
import com.paraizo.gerenciado_financeiro.domain.piggybank.PiggyBankMovement;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rendimento de um cofrinho dia a dia, como um CDB/caixinha de liquidez diaria: em cada dia util
 * o saldo rende {@code taxa DI do dia x percentual do CDI}, com juros compostos. O dinheiro guardado
 * num dia ja rende naquele dia; o dia de hoje ainda nao rendeu. O total de cada mes e arredondado
 * em centavos, e e esse valor arredondado que entra no saldo (o mesmo que vira a transacao de entrada).
 */
final class YieldCalculator {

    private static final MathContext MC = MathContext.DECIMAL64;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private YieldCalculator() {
    }

    record Result(
            /* rendimento por mes, so meses com valor > 0, em ordem */
            Map<YearMonth, BigDecimal> monthlyYield,
            BigDecimal balance,
            /* guardado - resgatado */
            BigDecimal invested,
            /* menor saldo em algum momento: negativo = resgatou mais do que tinha */
            BigDecimal minBalance,
            /* algum dia usou a taxa estimada (API do BC indisponivel) */
            boolean estimated) {

        static Result empty() {
            return new Result(Map.of(), BigDecimal.ZERO.setScale(2), BigDecimal.ZERO.setScale(2), BigDecimal.ZERO, false);
        }

        BigDecimal totalYield() {
            return monthlyYield.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal yieldIn(YearMonth month) {
            return monthlyYield.getOrDefault(month, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        }
    }

    /** {@code movements} em ordem de data. Movimentacoes depois de hoje sao ignoradas. */
    static Result compute(PiggyBank piggyBank, List<PiggyBankMovement> movements, CdiService.Rates rates, LocalDate today) {
        if (movements.isEmpty()) {
            return Result.empty();
        }
        Map<YearMonth, BigDecimal> monthly = new LinkedHashMap<>();
        BigDecimal balance = BigDecimal.ZERO;
        BigDecimal invested = BigDecimal.ZERO;
        BigDecimal minBalance = BigDecimal.ZERO;
        BigDecimal monthAccrual = BigDecimal.ZERO;
        boolean estimated = false;
        int next = 0;

        for (LocalDate day = movements.get(0).getDate(); !day.isAfter(today); day = day.plusDays(1)) {
            while (next < movements.size() && movements.get(next).getDate().equals(day)) {
                BigDecimal signed = movements.get(next++).signedAmount();
                balance = balance.add(signed);
                invested = invested.add(signed);
                minBalance = minBalance.min(balance);
            }
            if (day.isBefore(today) && balance.signum() > 0) {
                BigDecimal rate = rates.rateFor(day);
                if (rate != null) {
                    BigDecimal accrual = balance.multiply(rate, MC).multiply(piggyBank.percentageOn(day), MC)
                            .divide(HUNDRED, MC).divide(HUNDRED, MC);
                    monthAccrual = monthAccrual.add(accrual, MC);
                    balance = balance.add(accrual, MC);
                    estimated |= rates.isEstimated(day);
                }
            }
            boolean monthEnds = day.equals(today) || day.getDayOfMonth() == day.lengthOfMonth();
            if (monthEnds) {
                BigDecimal posted = monthAccrual.setScale(2, RoundingMode.HALF_EVEN);
                // o saldo segue com o valor em centavos, igual ao que foi lancado como entrada
                balance = balance.subtract(monthAccrual, MC).add(posted, MC);
                if (posted.signum() > 0) {
                    monthly.put(YearMonth.from(day), posted);
                }
                monthAccrual = BigDecimal.ZERO;
            }
        }
        return new Result(monthly, balance.setScale(2, RoundingMode.HALF_UP), invested.setScale(2, RoundingMode.HALF_UP),
                minBalance, estimated);
    }

    /** Taxa efetiva ao ano de um percentual do CDI, dado o CDI diario (em %). */
    static BigDecimal effectiveAnnualRate(BigDecimal cdiDailyPct, BigDecimal cdiPercentage) {
        BigDecimal daily = cdiDailyPct.multiply(cdiPercentage, MC).divide(HUNDRED, MC);
        return CdiService.annualFromDaily(daily);
    }
}
