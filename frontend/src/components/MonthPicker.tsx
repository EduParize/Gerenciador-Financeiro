import { useMonth } from '../lib/MonthContext'
import { addMonths, currentMonth, monthTitle } from '../lib/month'
import { IconChevronLeft, IconChevronRight } from './icons'

export function MonthPicker() {
  const { month, setMonth } = useMonth()
  const isCurrent = month === currentMonth()
  return (
    <div className="month-picker">
      <button className="btn icon" onClick={() => setMonth(addMonths(month, -1))} aria-label="Mês anterior">
        <IconChevronLeft />
      </button>
      <span className="label" aria-live="polite">{monthTitle(month)}</span>
      <button className="btn icon" onClick={() => setMonth(addMonths(month, 1))} aria-label="Próximo mês">
        <IconChevronRight />
      </button>
      {!isCurrent && (
        <button className="btn small" onClick={() => setMonth(currentMonth())}>Hoje</button>
      )}
    </div>
  )
}
