/** Contas de rendimento para o simulador dos cofrinhos (juros compostos mensais). */

export interface Simulation {
  final: number
  contributed: number
  yield: number
}

/**
 * Saldo depois de {@code months} meses rendendo {@code annualRate}% a.a., com {@code monthlyDeposit}
 * guardado no fim de cada mês.
 */
export function simulate(balance: number, monthlyDeposit: number, annualRate: number, months: number): Simulation {
  const m = Math.pow(1 + annualRate / 100, 1 / 12) - 1
  const growth = Math.pow(1 + m, months)
  const final = balance * growth + (m === 0 ? monthlyDeposit * months : (monthlyDeposit * (growth - 1)) / m)
  const contributed = balance + monthlyDeposit * months
  return { final, contributed, yield: final - contributed }
}

/** Alíquota de IR da renda fixa pelo prazo (tabela regressiva). Aproximação: usa o prazo total. */
export function incomeTaxRate(months: number): number {
  if (months <= 6) return 0.225
  if (months <= 12) return 0.2
  if (months <= 24) return 0.175
  return 0.15
}
