import { useState, type FormEvent } from 'react'
import { api, type GoalInput } from '../api/client'
import type { ColorSlot, Goal } from '../api/types'
import { ColorPicker } from '../components/ColorPicker'
import { slotColor } from '../lib/colors'
import { Empty, ErrorAlert } from '../components/Feedback'
import { IconEdit, IconPlus, IconTrash } from '../components/icons'
import { Meter } from '../components/Meter'
import { Modal } from '../components/Modal'
import { date, money, moneyInput, parseMoney, percent } from '../lib/format'
import { useAsync } from '../lib/useAsync'

export function GoalsPage() {
  const { data, error, loading, refreshing, reload } = useAsync(() => api.goals(), [])
  const [editing, setEditing] = useState<Goal | 'new' | null>(null)
  const [moving, setMoving] = useState<{ goal: Goal; direction: 1 | -1 } | null>(null)
  const [actionError, setActionError] = useState<Error | null>(null)

  async function remove(goal: Goal) {
    if (!confirm(`Apagar a meta "${goal.name}"?`)) return
    try {
      await api.deleteGoal(goal.id)
      reload()
    } catch (e) {
      setActionError(e as Error)
    }
  }

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Metas</h1>
          <p className="secondary" style={{ margin: '4px 0 0' }}>Junte dinheiro para objetivos: reserva de emergência, viagem, um carro…</p>
        </div>
        <button className="btn primary" onClick={() => setEditing('new')}><IconPlus /> Nova meta</button>
      </div>

      <ErrorAlert error={error ?? actionError} />
      {loading && <div className="skeleton" />}
      {data && data.length === 0 && (
        <div className="card">
          <Empty title="Nenhuma meta ainda">
            <p>Crie uma meta e vá guardando dinheiro nela aos poucos.</p>
          </Empty>
        </div>
      )}
      {data && data.length > 0 && (
        <div className={`grid grid-2${refreshing ? ' refreshing' : ''}`}>
          {data.map((g) => {
            const done = g.savedAmount >= g.targetAmount
            return (
              <div className="card" key={g.id}>
                <div className="card-header">
                  <div>
                    <h2 className="cell-category"><span className="swatch" style={{ background: slotColor(g.colorSlot) }} />{g.name}</h2>
                    <p>{g.deadline ? `Até ${date(g.deadline)}` : 'Sem prazo'}</p>
                  </div>
                  <div className="row-actions">
                    <button className="btn icon" onClick={() => setEditing(g)} aria-label={`Editar ${g.name}`}><IconEdit /></button>
                    <button className="btn icon" onClick={() => remove(g)} aria-label={`Apagar ${g.name}`}><IconTrash /></button>
                  </div>
                </div>
                <div className="stat-value">{money(g.savedAmount)}</div>
                <div className="stat-delta" style={{ marginBottom: 10 }}>de {money(g.targetAmount)}</div>
                <Meter percentage={g.percentage} color={slotColor(g.colorSlot)} large label={`Progresso de ${g.name}`} />
                <div className="meter-row">
                  <span className="num">{percent(g.percentage)}</span>
                  <span>
                    {done
                      ? '🎉 Meta alcançada!'
                      : g.monthlyNeeded != null
                        ? `Guarde ${money(g.monthlyNeeded)}/mês para chegar no prazo`
                        : g.deadline
                          ? 'Prazo vencido'
                          : `Faltam ${money(g.targetAmount - g.savedAmount)}`}
                  </span>
                </div>
                <div className="modal-footer" style={{ justifyContent: 'flex-start', marginTop: 14 }}>
                  <button className="btn small primary" onClick={() => setMoving({ goal: g, direction: 1 })}>Guardar</button>
                  <button className="btn small" onClick={() => setMoving({ goal: g, direction: -1 })} disabled={g.savedAmount <= 0}>Retirar</button>
                </div>
              </div>
            )
          })}
        </div>
      )}

      {editing && (
        <GoalForm
          goal={editing === 'new' ? undefined : editing}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null)
            reload()
          }}
        />
      )}
      {moving && (
        <MoveForm
          {...moving}
          onClose={() => setMoving(null)}
          onSaved={() => {
            setMoving(null)
            reload()
          }}
        />
      )}
    </>
  )
}

function GoalForm({ goal, onClose, onSaved }: { goal?: Goal; onClose: () => void; onSaved: () => void }) {
  const [name, setName] = useState(goal?.name ?? '')
  const [target, setTarget] = useState(goal ? moneyInput(goal.targetAmount) : '')
  const [deadline, setDeadline] = useState(goal?.deadline ?? '')
  const [colorSlot, setColorSlot] = useState<ColorSlot>(goal?.colorSlot ?? 3)
  const [error, setError] = useState<Error | null>(null)

  async function submit(e: FormEvent) {
    e.preventDefault()
    const amount = parseMoney(target)
    if (!name.trim() || !(amount > 0)) {
      setError(new Error('Informe o nome e um valor alvo maior que zero.'))
      return
    }
    const input: GoalInput = { name: name.trim(), targetAmount: amount, deadline: deadline || null, colorSlot }
    try {
      if (goal) await api.updateGoal(goal.id, input)
      else await api.createGoal(input)
      onSaved()
    } catch (err) {
      setError(err as Error)
    }
  }

  return (
    <Modal title={goal ? 'Editar meta' : 'Nova meta'} onClose={onClose}>
      <form onSubmit={submit} noValidate>
        <ErrorAlert error={error} />
        <div className="form-grid">
          <div className="field full">
            <label htmlFor="goal-name">Nome</label>
            <input id="goal-name" className="input" value={name} onChange={(e) => setName(e.target.value)} maxLength={60} placeholder="Ex.: Reserva de emergência" />
          </div>
          <div className="field">
            <label htmlFor="goal-target">Valor alvo (R$)</label>
            <input id="goal-target" className="input num" inputMode="decimal" value={target} onChange={(e) => setTarget(e.target.value)} placeholder="0,00" />
          </div>
          <div className="field">
            <label htmlFor="goal-deadline">Prazo (opcional)</label>
            <input id="goal-deadline" type="date" className="input" value={deadline} onChange={(e) => setDeadline(e.target.value)} />
          </div>
          <div className="field full">
            <label>Cor</label>
            <ColorPicker value={colorSlot} onChange={setColorSlot} />
          </div>
        </div>
        <div className="modal-footer">
          <button type="button" className="btn" onClick={onClose}>Cancelar</button>
          <button type="submit" className="btn primary">Salvar</button>
        </div>
      </form>
    </Modal>
  )
}

function MoveForm({ goal, direction, onClose, onSaved }: { goal: Goal; direction: 1 | -1; onClose: () => void; onSaved: () => void }) {
  const [value, setValue] = useState('')
  const [error, setError] = useState<Error | null>(null)

  async function submit(e: FormEvent) {
    e.preventDefault()
    const amount = parseMoney(value)
    if (!(amount > 0)) {
      setError(new Error('Informe um valor maior que zero.'))
      return
    }
    try {
      await api.moveGoal(goal.id, direction * Math.round(amount * 100) / 100)
      onSaved()
    } catch (err) {
      setError(err as Error)
    }
  }

  return (
    <Modal title={`${direction === 1 ? 'Guardar em' : 'Retirar de'} "${goal.name}"`} onClose={onClose}>
      <form onSubmit={submit} noValidate>
        <ErrorAlert error={error} />
        <div className="field">
          <label htmlFor="move-amount">Valor (R$)</label>
          <input id="move-amount" className="input num" inputMode="decimal" value={value} onChange={(e) => setValue(e.target.value)} placeholder="0,00" />
        </div>
        <p className="insight">Guardado hoje: {money(goal.savedAmount)} de {money(goal.targetAmount)}.</p>
        <div className="modal-footer">
          <button type="button" className="btn" onClick={onClose}>Cancelar</button>
          <button type="submit" className="btn primary">{direction === 1 ? 'Guardar' : 'Retirar'}</button>
        </div>
      </form>
    </Modal>
  )
}
