import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api/client'
import type { Budget, Category } from '../api/types'
import { slotColor } from '../lib/colors'
import { Empty, ErrorAlert } from '../components/Feedback'
import { IconTrash } from '../components/icons'
import { Meter, StatusBadge } from '../components/Meter'
import { severityOf } from '../lib/severity'
import { MonthPicker } from '../components/MonthPicker'
import { money, moneyInput, parseMoney, percent } from '../lib/format'
import { monthLong } from '../lib/month'
import { useMonth } from '../lib/MonthContext'
import { useAsync } from '../lib/useAsync'
import { useLookups } from '../lib/useLookups'

export function BudgetsPage() {
  const { month } = useMonth()
  const lookups = useLookups()
  // o dashboard já traz orçamentos com gasto + gasto por categoria (inclusive sem orçamento)
  const { data, error, loading, refreshing, reload } = useAsync(() => api.dashboard(month), [month])
  const [actionError, setActionError] = useState<Error | null>(null)
  const [copying, setCopying] = useState(false)

  const expenseCategories = lookups.categories.filter((c) => c.type === 'EXPENSE')
  const budgetByCategory = new Map(data?.budgets.map((b) => [b.category.id, b]))
  const spentByCategory = new Map(data?.expensesByCategory.map((s) => [s.category.id, s.total]))
  const totalLimit = data?.budgets.reduce((s, b) => s + b.limitAmount, 0) ?? 0
  const totalSpent = data?.budgets.reduce((s, b) => s + b.spent, 0) ?? 0

  async function run(action: () => Promise<unknown>) {
    try {
      setActionError(null)
      await action()
      reload()
    } catch (e) {
      setActionError(e as Error)
    }
  }

  async function copyPrevious() {
    setCopying(true)
    await run(() => api.copyBudgets(month))
    setCopying(false)
  }

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Orçamentos</h1>
          <p className="secondary" style={{ margin: '4px 0 0' }}>Defina quanto quer gastar no máximo em cada categoria.</p>
        </div>
        <div className="actions">
          <MonthPicker />
          <button className="btn" onClick={copyPrevious} disabled={copying}>Copiar do mês anterior</button>
        </div>
      </div>

      <ErrorAlert error={error ?? lookups.error ?? actionError} />
      {loading && <div className="skeleton" />}

      {data && (
        <div className={`stack${refreshing ? ' refreshing' : ''}`}>
          {data.budgets.length > 0 && (
            <div className="card">
              <div className="meter-row" style={{ marginTop: 0, marginBottom: 8 }}>
                <span style={{ color: 'var(--text-primary)', fontWeight: 600 }}>Total orçado em {monthLong(month)}</span>
                <span className="num">{money(totalSpent)} de {money(totalLimit)}</span>
              </div>
              <Meter percentage={totalLimit ? (totalSpent / totalLimit) * 100 : null} large label="Total do orçamento" />
              {data.income > 0 && (
                <p className="insight">
                  Os limites somam {percent((totalLimit / data.income) * 100)} da renda do mês ({money(data.income)}).
                </p>
              )}
            </div>
          )}

          <div className="card">
            {expenseCategories.length === 0 ? (
              <Empty title="Nenhuma categoria de saída">
                <p><Link to="/categorias">Crie categorias</Link> para definir orçamentos.</p>
              </Empty>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Categoria</th>
                      <th className="right">Gasto</th>
                      <th style={{ width: 170 }}>Limite (R$)</th>
                      <th style={{ minWidth: 200 }}>Uso</th>
                      <th><span className="visually-hidden">Ações</span></th>
                    </tr>
                  </thead>
                  <tbody>
                    {expenseCategories.map((c) => (
                      <BudgetRow
                        // remonta a linha quando o limite muda no servidor (ex.: copiar do mês anterior)
                        key={`${month}-${c.id}-${budgetByCategory.get(c.id)?.limitAmount ?? ''}`}
                        category={c}
                        budget={budgetByCategory.get(c.id)}
                        spent={spentByCategory.get(c.id) ?? 0}
                        onSave={(limit) => run(() => api.saveBudget(c.id, month, limit))}
                        onRemove={(b) => run(() => api.deleteBudget(b.id))}
                      />
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      )}
    </>
  )
}

interface RowProps {
  category: Category
  budget: Budget | undefined
  spent: number
  onSave: (limit: number) => void
  onRemove: (budget: Budget) => void
}

function BudgetRow({ category, budget, spent, onSave, onRemove }: RowProps) {
  const [value, setValue] = useState(budget ? moneyInput(budget.limitAmount) : '')
  const [invalid, setInvalid] = useState(false)

  function commit() {
    if (value.trim() === '') {
      setInvalid(false)
      if (budget) setValue(moneyInput(budget.limitAmount))
      return
    }
    const limit = parseMoney(value)
    if (!(limit > 0)) {
      setInvalid(true)
      return
    }
    setInvalid(false)
    if (!budget || Math.abs(budget.limitAmount - limit) >= 0.005) onSave(Math.round(limit * 100) / 100)
  }

  return (
    <tr>
      <td>
        <span className="cell-category">
          <span className="swatch" style={{ background: slotColor(category.colorSlot) }} />
          {category.name}
        </span>
      </td>
      <td className="amount">{money(spent)}</td>
      <td>
        <input
          className={`input num${invalid ? ' invalid' : ''}`}
          inputMode="decimal"
          placeholder="Sem limite"
          value={value}
          aria-label={`Limite de ${category.name}`}
          aria-invalid={invalid}
          onChange={(e) => setValue(e.target.value)}
          onBlur={commit}
          onKeyDown={(e) => e.key === 'Enter' && (e.target as HTMLInputElement).blur()}
        />
      </td>
      <td>
        {budget ? (
          <>
            <Meter percentage={budget.percentage} label={`Uso do orçamento de ${category.name}`} />
            <div className="meter-row">
              <StatusBadge severity={severityOf(budget.percentage)} />
              <span className="num">
                {budget.remaining >= 0 ? `Resta ${money(budget.remaining)}` : `Passou ${money(-budget.remaining)}`}
              </span>
            </div>
          </>
        ) : (
          <span className="muted">—</span>
        )}
      </td>
      <td>
        {budget && (
          <div className="row-actions">
            <button className="btn icon" onClick={() => onRemove(budget)} aria-label={`Remover limite de ${category.name}`}>
              <IconTrash />
            </button>
          </div>
        )}
      </td>
    </tr>
  )
}
