import { createContext, useContext } from 'react'

export interface MonthState {
  month: string
  setMonth: (month: string) => void
}

export const MonthContext = createContext<MonthState | null>(null)

/** Mês selecionado, compartilhado entre dashboard, transações e orçamentos. */
export function useMonth(): MonthState {
  const ctx = useContext(MonthContext)
  if (!ctx) throw new Error('useMonth precisa estar dentro de <MonthProvider>')
  return ctx
}
