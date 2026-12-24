export type Severity = 'good' | 'warning' | 'critical'

/** Até 80% ok, até 100% atenção, acima estourou. */
export function severityOf(percentage: number | null): Severity {
  if (percentage == null || percentage < 80) return 'good'
  if (percentage <= 100) return 'warning'
  return 'critical'
}
