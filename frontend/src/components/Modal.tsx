import { useEffect, useRef, type ReactNode } from 'react'
import { IconClose } from './icons'

interface Props {
  title: string
  onClose: () => void
  children: ReactNode
}

export function Modal({ title, onClose, children }: Props) {
  const ref = useRef<HTMLDivElement>(null)
  const onCloseRef = useRef(onClose)
  useEffect(() => {
    onCloseRef.current = onClose
  })

  // Só ao abrir: foca o primeiro campo e escuta o Esc.
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && onCloseRef.current()
    document.addEventListener('keydown', onKey)
    ref.current?.querySelector<HTMLElement>('input, select, button:not(.btn.icon)')?.focus()
    return () => document.removeEventListener('keydown', onKey)
  }, [])

  return (
    <div className="modal-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div className="modal" role="dialog" aria-modal="true" aria-labelledby="modal-title" ref={ref}>
        <div className="modal-header">
          <h2 id="modal-title">{title}</h2>
          <button className="btn icon" onClick={onClose} aria-label="Fechar">
            <IconClose />
          </button>
        </div>
        {children}
      </div>
    </div>
  )
}
