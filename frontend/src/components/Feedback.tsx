import type { ReactNode } from 'react'

export function ErrorAlert({ error }: { error: Error | undefined | null }) {
  if (!error) return null
  return <div className="alert" role="alert">{error.message}</div>
}

export function Empty({ title, children }: { title: string; children?: ReactNode }) {
  return (
    <div className="empty">
      <strong>{title}</strong>
      {children}
    </div>
  )
}
