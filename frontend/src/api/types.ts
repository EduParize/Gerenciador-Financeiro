export type TransactionType = 'INCOME' | 'EXPENSE'
export type RepeatMode = 'NONE' | 'INSTALLMENT' | 'RECURRING' | 'FIXED'
/** Alcance de edição/exclusão: só esta, esta e as próximas, ou o grupo/fixo inteiro. */
export type ChangeScope = 'SINGLE' | 'FUTURE' | 'ALL'

/** Posição 1-8 na paleta categórica (ver --series-N em index.css). */
export type ColorSlot = 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8

export interface Category {
  id: string
  name: string
  type: TransactionType
  colorSlot: ColorSlot
}

export interface Wallet {
  id: string
  name: string
  description: string | null
  initialBalance: number
  balance: number
}

export interface Transaction {
  id: string
  type: TransactionType
  description: string
  amount: number
  date: string
  category: Category
  walletId: string
  walletName: string
  groupId: string | null
  installmentNumber: number | null
  installmentTotal: number | null
  /** Lançamento fixo (sem fim) que gerou esta transação. */
  recurrenceId: string | null
  /** Rendimento automático deste cofrinho (não editável). */
  piggyBankId: string | null
}

export interface Recurrence {
  id: string
  type: TransactionType
  description: string
  amount: number
  category: Category
  walletId: string
  walletName: string
  startDate: string
  endDate: string | null
  nextDate: string | null
  active: boolean
}

export interface RecurrenceInput {
  description: string
  amount: number
  categoryId: string
  walletId: string
}

export interface TransactionInput {
  type: TransactionType
  description: string
  amount: number
  date: string
  categoryId: string
  walletId: string
  repeatMode?: RepeatMode
  repeatCount?: number
}

export interface Budget {
  id: string
  category: Category
  month: string
  limitAmount: number
  spent: number
  remaining: number
  percentage: number
}

export interface Goal {
  id: string
  name: string
  targetAmount: number
  savedAmount: number
  percentage: number
  deadline: string | null
  monthlyNeeded: number | null
  colorSlot: ColorSlot
}

export interface CategoryShare {
  category: Category
  total: number
  percentage: number
  count: number
}

export interface MonthTotals {
  month: string
  income: number
  expense: number
}

export interface Dashboard {
  month: string
  income: number
  expense: number
  balance: number
  spentPercentage: number | null
  previousExpense: number
  dailyAverageExpense: number | null
  projectedExpense: number | null
  /** Saldo livre nas contas (sem o que está nos cofrinhos). */
  totalBalance: number
  /** Guardado nos cofrinhos, com rendimentos. */
  savedBalance: number
  expensesByCategory: CategoryShare[]
  incomesByCategory: CategoryShare[]
  history: MonthTotals[]
  budgets: Budget[]
  largestExpenses: Transaction[]
}

export type MovementKind = 'DEPOSIT' | 'WITHDRAWAL'

export interface PiggyBank {
  id: string
  name: string
  walletId: string
  walletName: string
  colorSlot: ColorSlot
  /** Ex.: 100 = 100% do CDI. */
  cdiPercentage: number
  /** % ao ano com o CDI atual. */
  effectiveAnnualRate: number
  targetAmount: number | null
  targetPercentage: number | null
  balance: number
  invested: number
  totalYield: number
  yieldThisMonth: number
  projectedIn12Months: number
  /** Algum dia usou a taxa estimada (API do Banco Central fora do ar). */
  estimated: boolean
  since: string | null
}

export interface PiggyBanksOverview {
  cdi: { annualRate: number; dailyRate: number; date: string | null; estimated: boolean }
  totalBalance: number
  totalYield: number
  yieldThisMonth: number
  items: PiggyBank[]
}

export interface PiggyBankMovement {
  id: string
  kind: MovementKind
  amount: number
  date: string
  fromWallet: boolean
}

export interface PiggyBankInput {
  name: string
  walletId: string
  cdiPercentage: number
  colorSlot: number
  targetAmount: number | null
  initialAmount?: number
  initialDate?: string
  fromWallet?: boolean
}
