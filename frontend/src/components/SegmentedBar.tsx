import { useState } from 'react'
import type { CategoryShare } from '../api/types'
import { money, percent } from '../lib/format'
import { slotColor, slotInk } from '../lib/colors'

interface Part {
  key: string
  name: string
  total: number
  percentage: number
  color: string
  ink: string
}

/** Até 6 blocos: as 5 maiores categorias + "Outras" com o resto. */
function toParts(shares: CategoryShare[], grandTotal: number): Part[] {
  const parts: Part[] = shares.slice(0, shares.length > 6 ? 5 : 6).map((s) => ({
    key: s.category.id,
    name: s.category.name,
    total: s.total,
    percentage: s.percentage,
    color: slotColor(s.category.colorSlot),
    ink: slotInk(s.category.colorSlot),
  }))
  if (shares.length > 6) {
    const rest = shares.slice(5).reduce((sum, s) => sum + s.total, 0)
    parts.push({
      key: 'other',
      name: `Outras (${shares.length - 5})`,
      total: rest,
      percentage: grandTotal ? (rest / grandTotal) * 100 : 0,
      color: 'var(--series-other)',
      ink: '#ffffff',
    })
  }
  return parts
}

/**
 * Parte-de-um-todo: cada bloco é a fatia da categoria no total. O valor também está na
 * tabela logo abaixo, então hover nunca é a única forma de ler um número.
 */
export function SegmentedBar({ shares, total, label }: { shares: CategoryShare[]; total: number; label: string }) {
  const [active, setActive] = useState<string | null>(null)
  const parts = toParts(shares, total)
  const activePart = parts.find((p) => p.key === active)

  return (
    <div>
      <div className="segbar" role="img" aria-label={`${label}: ${parts.map((p) => `${p.name} ${percent(p.percentage)}`).join(', ')}`}>
        {parts.map((p) => (
          <div
            key={p.key}
            className="segbar-part"
            tabIndex={0}
            aria-label={`${p.name}: ${money(p.total)}, ${percent(p.percentage)}`}
            style={{ flexGrow: p.total, flexBasis: 0, background: p.color, color: p.ink, opacity: active && active !== p.key ? 0.45 : 1 }}
            onMouseEnter={() => setActive(p.key)}
            onMouseLeave={() => setActive(null)}
            onFocus={() => setActive(p.key)}
            onBlur={() => setActive(null)}
          >
            {/* rótulo só quando cabe com folga */}
            {p.percentage >= 9 ? `${Math.round(p.percentage)}%` : ''}
          </div>
        ))}
      </div>
      <div className="meter-row" aria-live="polite" style={{ minHeight: 20 }}>
        {activePart ? (
          <span>
            <strong style={{ color: 'var(--text-primary)' }}>{activePart.name}</strong> · {money(activePart.total)} · {percent(activePart.percentage)}
          </span>
        ) : (
          <span className="muted">Passe o mouse sobre um bloco para ver o valor</span>
        )}
      </div>
      <div className="legend">
        {parts.map((p) => (
          <span key={p.key} className="legend-item">
            <span className="swatch" style={{ background: p.color }} />
            {p.name}
          </span>
        ))}
      </div>
    </div>
  )
}
