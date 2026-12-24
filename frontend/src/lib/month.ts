/** Meses no formato da API: "2026-03". */

export function currentMonth(): string {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
}

export function addMonths(month: string, delta: number): string {
  const [y, m] = month.split('-').map(Number)
  const d = new Date(y, m - 1 + delta, 1)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
}

const longFmt = new Intl.DateTimeFormat('pt-BR', { month: 'long', year: 'numeric' })
const shortFmt = new Intl.DateTimeFormat('pt-BR', { month: 'short' })

function toDate(month: string) {
  const [y, m] = month.split('-').map(Number)
  return new Date(y, m - 1, 1)
}

/** "março de 2026" */
export const monthLong = (month: string) => longFmt.format(toDate(month))

/** "Março de 2026" (só a primeira letra maiúscula) */
export const monthTitle = (month: string) => {
  const s = monthLong(month)
  return s.charAt(0).toUpperCase() + s.slice(1)
}

/** "mar" */
export const monthShort = (month: string) => shortFmt.format(toDate(month)).replace('.', '')

/** Data padrão ao lançar uma transação no mês selecionado: hoje, se for o mês atual; senão o dia 1. */
export function defaultDateFor(month: string): string {
  const today = new Date()
  const todayIso = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}-${String(today.getDate()).padStart(2, '0')}`
  return todayIso.startsWith(month) ? todayIso : `${month}-01`
}
