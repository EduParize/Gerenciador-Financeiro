const brl = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })
const brlCompact = new Intl.NumberFormat('pt-BR', {
  style: 'currency',
  currency: 'BRL',
  notation: 'compact',
  maximumFractionDigits: 1,
})
const pct = new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 1 })

export const money = (value: number) => brl.format(value)

/** Para eixos: R$ 0 / R$ 1 mil / R$ 10 mil. */
export const moneyCompact = (value: number) => (Math.abs(value) < 1000 ? brl.format(value).replace(/,00$/, '') : brlCompact.format(value))

const rateFmt = new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 2 })

/** Taxas de juros: 13,65% (duas casas, como o mercado mostra). */
export const rate = (value: number | null | undefined) => (value == null ? '—' : `${rateFmt.format(value)}%`)

export const percent = (value: number | null | undefined) => (value == null ? '—' : `${pct.format(value)}%`)

/** "2026-03-05" -> "05/03/2026" (sem passar por Date para não sofrer com fuso). */
export function date(iso: string): string {
  const [y, m, d] = iso.split('-')
  return `${d}/${m}/${y}`
}

/**
 * Aceita "1234.56", "1.234,56", "1234,5", "R$ 10". Retorna NaN se não for número.
 */
export function parseMoney(input: string): number {
  let s = input.replace(/[R$\s]/g, '')
  if (s.includes(',')) s = s.replace(/\./g, '').replace(',', '.')
  if (s === '') return NaN
  return Number(s)
}

/** Valor para preencher um input de dinheiro na edição: 1234.5 -> "1234,50". */
export const moneyInput = (value: number) => value.toFixed(2).replace('.', ',')
