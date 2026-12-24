import { useState } from 'react'
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import type { MonthTotals } from '../api/types'
import { money, moneyCompact } from '../lib/format'
import { monthShort, monthTitle } from '../lib/month'

/* Duas séries = slots 1 e 2 da paleta categórica (par adjacente validado p/ daltonismo). */
const SERIES = [
  { key: 'income', name: 'Entradas', color: 'var(--series-1)' },
  { key: 'expense', name: 'Saídas', color: 'var(--series-2)' },
] as const

interface TooltipItem {
  dataKey?: string | number
  value?: number | string
}

function HistoryTooltip({ active, payload, label }: { active?: boolean; payload?: TooltipItem[]; label?: string }) {
  if (!active || !payload?.length || !label) return null
  const income = Number(payload.find((p) => p.dataKey === 'income')?.value ?? 0)
  const expense = Number(payload.find((p) => p.dataKey === 'expense')?.value ?? 0)
  return (
    <div className="chart-tooltip">
      <div className="title">{monthTitle(label)}</div>
      {SERIES.map((s) => (
        <div className="row" key={s.key}>
          <span><span className="swatch" style={{ background: s.color }} />{s.name}</span>
          <span className="num">{money(s.key === 'income' ? income : expense)}</span>
        </div>
      ))}
      <div className="row" style={{ marginTop: 4, paddingTop: 4, borderTop: '1px solid var(--grid)' }}>
        <span>Saldo</span>
        <span className={`num ${income - expense >= 0 ? 'positive' : 'negative'}`}>{money(income - expense)}</span>
      </div>
    </div>
  )
}

export function HistoryChart({ history }: { history: MonthTotals[] }) {
  const [showTable, setShowTable] = useState(false)

  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12, flexWrap: 'wrap' }}>
        <div className="legend" style={{ marginTop: 0 }}>
          {SERIES.map((s) => (
            <span key={s.key} className="legend-item">
              <span className="swatch" style={{ background: s.color }} />
              {s.name}
            </span>
          ))}
        </div>
        <button className="btn small" onClick={() => setShowTable((v) => !v)} aria-pressed={showTable}>
          {showTable ? 'Ver gráfico' : 'Ver tabela'}
        </button>
      </div>

      {showTable ? (
        <div className="table-wrap" style={{ marginTop: 12 }}>
          <table>
            <thead>
              <tr><th>Mês</th><th className="right">Entradas</th><th className="right">Saídas</th><th className="right">Saldo</th></tr>
            </thead>
            <tbody>
              {history.map((h) => (
                <tr key={h.month}>
                  <td>{monthTitle(h.month)}</td>
                  <td className="amount">{money(h.income)}</td>
                  <td className="amount">{money(h.expense)}</td>
                  <td className={`amount ${h.income - h.expense >= 0 ? 'positive' : 'negative'}`}>{money(h.income - h.expense)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : (
        <div style={{ height: 260, marginTop: 12 }}>
          <ResponsiveContainer width="100%" height="100%">
            <BarChart data={history} barGap={2} barCategoryGap="28%" margin={{ top: 8, right: 4, bottom: 0, left: 0 }}>
              <CartesianGrid vertical={false} stroke="var(--grid)" />
              <XAxis
                dataKey="month"
                tickFormatter={monthShort}
                tickLine={false}
                axisLine={{ stroke: 'var(--axis)' }}
                tick={{ fill: 'var(--text-muted)', fontSize: 12 }}
              />
              <YAxis
                tickFormatter={moneyCompact}
                tickLine={false}
                axisLine={false}
                width={76}
                tick={{ fill: 'var(--text-muted)', fontSize: 12 }}
              />
              <Tooltip content={<HistoryTooltip />} cursor={{ fill: 'var(--surface-2)' }} />
              {SERIES.map((s) => (
                <Bar key={s.key} dataKey={s.key} name={s.name} fill={s.color} radius={[4, 4, 0, 0]} maxBarSize={24} isAnimationActive={false} />
              ))}
            </BarChart>
          </ResponsiveContainer>
        </div>
      )}
    </div>
  )
}
