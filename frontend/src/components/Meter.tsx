import { severityOf, type Severity } from '../lib/severity'

const fillBySeverity: Record<Severity, string> = {
  good: 'var(--accent)',
  warning: 'var(--status-warning)',
  critical: 'var(--status-critical)',
}

interface MeterProps {
  /** 0-100+; valores acima de 100 enchem a barra inteira. */
  percentage: number | null
  /** Cor fixa (ex.: cor da meta). Sem ela, a cor segue a severidade. */
  color?: string
  large?: boolean
  label: string
}

export function Meter({ percentage, color, large, label }: MeterProps) {
  const value = Math.max(0, Math.min(100, percentage ?? 0))
  const fill = color ?? fillBySeverity[severityOf(percentage)]
  return (
    <div
      className={`meter${large ? ' lg' : ''}`}
      style={{ ['--fill' as string]: fill }}
      role="meter"
      aria-label={label}
      aria-valuemin={0}
      aria-valuemax={100}
      aria-valuenow={Math.round(percentage ?? 0)}
    >
      <div className="meter-fill" style={{ width: `${value}%` }} />
    </div>
  )
}

const statusText: Record<Severity, { icon: string; text: string }> = {
  good: { icon: '✓', text: 'Dentro do limite' },
  warning: { icon: '!', text: 'Perto do limite' },
  critical: { icon: '×', text: 'Limite estourado' },
}

/** Status nunca só pela cor: ícone + texto. */
export function StatusBadge({ severity, text }: { severity: Severity; text?: string }) {
  const s = statusText[severity]
  return (
    <span className="status">
      <span className={`status-icon ${severity}`} aria-hidden="true">{s.icon}</span>
      {text ?? s.text}
    </span>
  )
}
