import { useState, type ReactNode } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api/client'
import type { Dashboard } from '../api/types'
import { slotColor } from '../lib/colors'
import { Empty, ErrorAlert } from '../components/Feedback'
import { HistoryChart } from '../components/HistoryChart'
import { IconPlus } from '../components/icons'
import { Meter, StatusBadge } from '../components/Meter'
import { severityOf } from '../lib/severity'
import { MonthPicker } from '../components/MonthPicker'
import { SegmentedBar } from '../components/SegmentedBar'
import { TransactionForm } from '../components/TransactionForm'
import { date, money, percent } from '../lib/format'
import { addMonths, currentMonth, defaultDateFor, monthLong, monthShort } from '../lib/month'
import { useMonth } from '../lib/MonthContext'
import { useAsync } from '../lib/useAsync'
import { useLookups } from '../lib/useLookups'

export function DashboardPage() {
  const { month } = useMonth()
  const { data, error, loading, refreshing, reload } = useAsync(() => api.dashboard(month), [month])
  const lookups = useLookups()
  const [formOpen, setFormOpen] = useState(false)

  return (
    <>
      <div className="page-header">
        <h1>Visão geral</h1>
        <div className="actions">
          <MonthPicker />
          <button className="btn primary" onClick={() => setFormOpen(true)} disabled={!lookups.loaded}>
            <IconPlus /> Nova transação
          </button>
        </div>
      </div>

      <ErrorAlert error={error ?? lookups.error} />
      {loading && <div className="skeleton" />}
      {data && (
        <div className={refreshing ? 'refreshing' : undefined}>
          <Content data={data} onAdd={() => setFormOpen(true)} />
        </div>
      )}

      {formOpen && (
        <TransactionForm
          categories={lookups.categories}
          wallets={lookups.wallets}
          defaultDate={defaultDateFor(month)}
          onClose={() => setFormOpen(false)}
          onSaved={() => {
            setFormOpen(false)
            reload()
          }}
        />
      )}
    </>
  )
}

function Content({ data, onAdd }: { data: Dashboard; onAdd: () => void }) {
  const hasData = data.income > 0 || data.expense > 0
  const previousMonth = addMonths(data.month, -1)
  const expenseDelta = data.previousExpense > 0 ? ((data.expense - data.previousExpense) / data.previousExpense) * 100 : null

  if (!hasData) {
    return (
      <div className="card">
        <Empty title={`Nenhuma transação em ${monthLong(data.month)}`}>
          <p>Registre suas entradas e saídas para ver quanto da sua renda está sendo gasto.</p>
          <button className="btn primary" onClick={onAdd}><IconPlus /> Registrar a primeira</button>
        </Empty>
      </div>
    )
  }

  return (
    <div className="stack">
      <HeroCard data={data} />

      <div className="grid grid-4">
        <Stat label="Entradas" value={money(data.income)} />
        <Stat
          label="Saídas"
          value={money(data.expense)}
          delta={expenseDelta == null ? undefined : (
            // gastar mais é ruim: alta em vermelho, queda em verde
            <span className={expenseDelta > 0 ? 'negative' : 'positive'}>
              {expenseDelta > 0 ? '▲' : '▼'} {percent(Math.abs(expenseDelta))} vs {monthShort(previousMonth)}
            </span>
          )}
        />
        <Stat
          label="Saldo do mês"
          value={<span className={data.balance >= 0 ? 'positive' : 'negative'}>{money(data.balance)}</span>}
          delta={data.income > 0 ? `Você guardou ${percent(Math.max(0, (data.balance / data.income) * 100))} da renda` : undefined}
        />
        <Stat
          label="Saldo nas contas"
          value={money(data.totalBalance)}
          delta={data.savedBalance > 0
            ? <>Livre, até hoje · <Link to="/cofrinhos">+ {money(data.savedBalance)} em cofrinhos</Link></>
            : 'Somando todas as contas, até hoje'}
        />
      </div>

      <div className="grid grid-2">
        <div className="card span-2">
          <div className="card-header">
            <div>
              <h2>Entradas e saídas</h2>
              <p>Últimos 6 meses</p>
            </div>
          </div>
          <HistoryChart history={data.history} />
        </div>

        <CategoriesCard data={data} />
        <BudgetsCard data={data} />
        <PaceCard data={data} />
        <LargestCard data={data} />
      </div>
    </div>
  )
}

function HeroCard({ data }: { data: Dashboard }) {
  const severity = severityOf(data.spentPercentage)
  return (
    <div className="card">
      <div className="hero">
        <div>
          {data.spentPercentage != null ? (
            <>
              <div className="hero-figure">{percent(data.spentPercentage)}</div>
              <div className="hero-caption">
                da renda de {monthLong(data.month)} já foi gasta ({money(data.expense)} de {money(data.income)})
              </div>
              <div style={{ marginTop: 16 }}>
                <Meter percentage={data.spentPercentage} large label="Percentual da renda gasto" />
                <div className="meter-row">
                  <StatusBadge
                    severity={severity}
                    text={severity === 'good' ? 'Gastos sob controle' : severity === 'warning' ? 'Mais de 80% da renda gasta' : 'Gastou mais do que entrou'}
                  />
                  <span className="num">{data.balance >= 0 ? `Sobram ${money(data.balance)}` : `Faltam ${money(-data.balance)}`}</span>
                </div>
              </div>
            </>
          ) : (
            <>
              <div className="hero-figure">{money(data.expense)}</div>
              <div className="hero-caption">gastos em {monthLong(data.month)}. Registre suas entradas para ver o percentual da renda.</div>
            </>
          )}
        </div>
        <div>
          <h2 style={{ marginBottom: 12 }}>Para onde foi o dinheiro</h2>
          {data.expensesByCategory.length ? (
            <SegmentedBar shares={data.expensesByCategory} total={data.expense} label="Gastos por categoria" />
          ) : (
            <p className="muted">Nenhuma saída neste mês.</p>
          )}
        </div>
      </div>
    </div>
  )
}

function Stat({ label, value, delta }: { label: string; value: ReactNode; delta?: ReactNode }) {
  return (
    <div className="card">
      <div className="stat-label">{label}</div>
      <div className="stat-value">{value}</div>
      {delta && <div className="stat-delta">{delta}</div>}
    </div>
  )
}

function CategoriesCard({ data }: { data: Dashboard }) {
  return (
    <div className="card">
      <div className="card-header">
        <div>
          <h2>Gastos por categoria</h2>
          <p>Fatia de cada categoria no total de saídas</p>
        </div>
      </div>
      {data.expensesByCategory.length === 0 ? (
        <p className="muted">Nenhuma saída neste mês.</p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>Categoria</th><th className="right">Valor</th><th className="right">%</th></tr>
            </thead>
            <tbody>
              {data.expensesByCategory.map((s) => (
                <tr key={s.category.id}>
                  <td>
                    <span className="cell-category">
                      <span className="swatch" style={{ background: slotColor(s.category.colorSlot) }} />
                      {s.category.name}
                      <span className="muted" style={{ fontSize: '0.8rem' }}>{s.count}×</span>
                    </span>
                  </td>
                  <td className="amount">{money(s.total)}</td>
                  <td className="amount secondary">{percent(s.percentage)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  )
}

function BudgetsCard({ data }: { data: Dashboard }) {
  return (
    <div className="card">
      <div className="card-header">
        <div>
          <h2>Orçamentos</h2>
          <p>Limites por categoria neste mês</p>
        </div>
        <Link to="/orcamentos" className="btn small">Gerenciar</Link>
      </div>
      {data.budgets.length === 0 ? (
        <p className="muted">
          Nenhum limite definido. <Link to="/orcamentos">Defina orçamentos</Link> para ser avisado antes de gastar demais.
        </p>
      ) : (
        <div className="stack" style={{ gap: 14 }}>
          {data.budgets.map((b) => (
            <div key={b.id}>
              <div className="meter-row" style={{ marginTop: 0, marginBottom: 6 }}>
                <span style={{ color: 'var(--text-primary)', fontWeight: 500 }}>{b.category.name}</span>
                <span className="num">{money(b.spent)} de {money(b.limitAmount)}</span>
              </div>
              <Meter percentage={b.percentage} label={`Orçamento de ${b.category.name}`} />
              <div className="meter-row">
                <StatusBadge severity={severityOf(b.percentage)} />
                <span className="num">{percent(b.percentage)}</span>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  )
}

function PaceCard({ data }: { data: Dashboard }) {
  const projectionOverIncome = data.projectedExpense != null && data.income > 0 && data.projectedExpense > data.income
  return (
    <div className="card">
      <div className="card-header">
        <div>
          <h2>Ritmo de gastos</h2>
          <p>Média e previsão para o mês</p>
        </div>
      </div>
      <ul className="list">
        <li>
          <span>Média por dia</span>
          <span className="num">{data.dailyAverageExpense != null ? money(data.dailyAverageExpense) : '—'}</span>
        </li>
        {data.projectedExpense != null ? (
          <li>
            <span>Previsão até o fim do mês</span>
            <span className="num">{money(data.projectedExpense)}</span>
          </li>
        ) : data.month === currentMonth() && (
          <li>
            <span>Previsão até o fim do mês</span>
            <span className="muted">a partir do 7º dia</span>
          </li>
        )}
        <li>
          <span>Gastos em {monthLong(addMonths(data.month, -1))}</span>
          <span className="num">{money(data.previousExpense)}</span>
        </li>
      </ul>
      {data.projectedExpense != null && data.income > 0 && (
        <p className="insight">
          {projectionOverIncome ? (
            <StatusBadge severity="critical" text={`No ritmo atual, os gastos passam a renda em ${money(data.projectedExpense - data.income)}.`} />
          ) : (
            <StatusBadge severity="good" text={`No ritmo atual, devem sobrar ${money(data.income - data.projectedExpense)}.`} />
          )}
        </p>
      )}
    </div>
  )
}

function LargestCard({ data }: { data: Dashboard }) {
  return (
    <div className="card">
      <div className="card-header">
        <div>
          <h2>Maiores gastos</h2>
          <p>As 5 maiores saídas do mês</p>
        </div>
        <Link to="/transacoes" className="btn small">Ver todas</Link>
      </div>
      {data.largestExpenses.length === 0 ? (
        <p className="muted">Nenhuma saída neste mês.</p>
      ) : (
        <ul className="list">
          {data.largestExpenses.map((t) => (
            <li key={t.id}>
              <span className="cell-category" style={{ minWidth: 0 }}>
                <span className="swatch" style={{ background: slotColor(t.category.colorSlot) }} />
                <span style={{ minWidth: 0 }}>
                  <div className="title">{t.description}</div>
                  <div className="sub">{t.category.name} · {date(t.date)}</div>
                </span>
              </span>
              <span className="num" style={{ fontWeight: 500 }}>{money(t.amount)}</span>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
