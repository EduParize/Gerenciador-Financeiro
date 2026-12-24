import type {
  Budget,
  Category,
  ChangeScope,
  Dashboard,
  Goal,
  MovementKind,
  PiggyBank,
  PiggyBankInput,
  PiggyBankMovement,
  PiggyBanksOverview,
  Recurrence,
  RecurrenceInput,
  Transaction,
  TransactionInput,
  TransactionType,
  Wallet,
} from './types'

export const API_URL: string = import.meta.env.VITE_API_URL ?? '/api'

export class ApiError extends Error {
  readonly status: number
  readonly fields: Record<string, string>

  constructor(status: number, message: string, fields: Record<string, string> = {}) {
    super(message)
    this.status = status
    this.fields = fields
  }
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  let response: Response
  try {
    response = await fetch(`${API_URL}${path}`, {
      ...init,
      headers: { 'Content-Type': 'application/json', ...init.headers },
    })
  } catch {
    throw new ApiError(0, 'Não foi possível falar com o servidor. Ele está rodando?')
  }
  if (!response.ok) {
    const body = await response.json().catch(() => null)
    throw new ApiError(response.status, body?.message ?? `Erro ${response.status}`, body?.fields ?? {})
  }
  if (response.status === 204) return undefined as T
  return response.json() as Promise<T>
}

const send = <T>(method: string, path: string, body?: unknown) =>
  request<T>(path, { method, body: body === undefined ? undefined : JSON.stringify(body) })

export interface TransactionFilter {
  type?: TransactionType | ''
  categoryId?: string
  walletId?: string
  search?: string
}

function query(params: Record<string, string | undefined>): string {
  const entries = Object.entries(params).filter((e): e is [string, string] => !!e[1])
  return new URLSearchParams(entries).toString()
}

export const api = {
  dashboard: (month: string) => request<Dashboard>(`/dashboard?month=${month}`),

  transactions: (month: string, f: TransactionFilter = {}) =>
    request<Transaction[]>(`/transactions?${query({ month, type: f.type || undefined, categoryId: f.categoryId, walletId: f.walletId, search: f.search })}`),
  createTransaction: (input: TransactionInput) => send<Transaction[]>('POST', '/transactions', input),
  updateTransaction: (id: string, input: TransactionInput, scope: ChangeScope = 'SINGLE') =>
    send<Transaction>('PUT', `/transactions/${id}?scope=${scope}`, input),
  deleteTransaction: (id: string, scope: ChangeScope = 'SINGLE') =>
    send<{ deleted: number }>('DELETE', `/transactions/${id}?scope=${scope}`),

  recurrences: () => request<Recurrence[]>('/recurrences'),
  updateRecurrence: (id: string, input: RecurrenceInput) => send<Recurrence>('PUT', `/recurrences/${id}`, input),
  stopRecurrence: (id: string) => send<Recurrence>('POST', `/recurrences/${id}/stop`),
  deleteRecurrence: (id: string) => send<{ deleted: number }>('DELETE', `/recurrences/${id}`),
  exportUrl: (month: string) => `${API_URL}/transactions/export?month=${month}`,

  categories: () => request<Category[]>('/categories'),
  createCategory: (c: Omit<Category, 'id'>) => send<Category>('POST', '/categories', c),
  updateCategory: (id: string, c: Omit<Category, 'id'>) => send<Category>('PUT', `/categories/${id}`, c),
  deleteCategory: (id: string) => send<void>('DELETE', `/categories/${id}`),

  wallets: () => request<Wallet[]>('/wallets'),
  createWallet: (w: WalletInput) => send<Wallet>('POST', '/wallets', w),
  updateWallet: (id: string, w: WalletInput) => send<Wallet>('PUT', `/wallets/${id}`, w),
  deleteWallet: (id: string) => send<void>('DELETE', `/wallets/${id}`),

  budgets: (month: string) => request<Budget[]>(`/budgets?month=${month}`),
  saveBudget: (categoryId: string, month: string, limitAmount: number) =>
    send<Budget>('PUT', '/budgets', { categoryId, month, limitAmount }),
  copyBudgets: (month: string) => send<Budget[]>('POST', `/budgets/copy-previous?month=${month}`),
  deleteBudget: (id: string) => send<void>('DELETE', `/budgets/${id}`),

  piggyBanks: () => request<PiggyBanksOverview>('/piggy-banks'),
  createPiggyBank: (p: PiggyBankInput) => send<PiggyBank>('POST', '/piggy-banks', p),
  updatePiggyBank: (id: string, p: PiggyBankInput) => send<PiggyBank>('PUT', `/piggy-banks/${id}`, p),
  deletePiggyBank: (id: string) => send<void>('DELETE', `/piggy-banks/${id}`),
  piggyMovements: (id: string) => request<PiggyBankMovement[]>(`/piggy-banks/${id}/movements`),
  addPiggyMovement: (id: string, m: { kind: MovementKind; amount: number; date: string; fromWallet: boolean }) =>
    send<PiggyBank>('POST', `/piggy-banks/${id}/movements`, m),
  deletePiggyMovement: (id: string, movementId: string) =>
    send<PiggyBank>('DELETE', `/piggy-banks/${id}/movements/${movementId}`),

  goals: () => request<Goal[]>('/goals'),
  createGoal: (g: GoalInput) => send<Goal>('POST', '/goals', g),
  updateGoal: (id: string, g: GoalInput) => send<Goal>('PUT', `/goals/${id}`, g),
  moveGoal: (id: string, amount: number) => send<Goal>('POST', `/goals/${id}/movements`, { amount }),
  deleteGoal: (id: string) => send<void>('DELETE', `/goals/${id}`),
}

export interface WalletInput {
  name: string
  description: string | null
  initialBalance: number
}

export interface GoalInput {
  name: string
  targetAmount: number
  deadline: string | null
  colorSlot: number
}
