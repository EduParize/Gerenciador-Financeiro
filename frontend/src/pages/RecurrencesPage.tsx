import { useState, type FormEvent, type ReactNode } from 'react'
import { api } from '../api/client'
import type { Category, Recurrence, Wallet } from '../api/types'
import { Empty, ErrorAlert } from '../components/Feedback'
import { IconEdit, IconTrash } from '../components/icons'
import { Modal } from '../components/Modal'
import { slotColor } from '../lib/colors'
import { date, money, moneyInput, parseMoney } from '../lib/format'
import { useAsync } from '../lib/useAsync'
import { useLookups } from '../lib/useLookups'

/** Lançamentos fixos sem data para acabar: salário, aluguel, assinaturas… */
export function RecurrencesPage() {
  const lookups = useLookups()
  const { data, error, loading, refreshing, reload } = useAsync(() => api.recurrences(), [])
  const [editing, setEditing] = useState<Recurrence | null>(null)
  const [stopping, setStopping] = useState<Recurrence | null>(null)
  const [deleting, setDeleting] = useState<Recurrence | null>(null)
  const [actionError, setActionError] = useState<Error | null>(null)

  const active = data?.filter((r) => r.active) ?? []
  const ended = data?.filter((r) => !r.active) ?? []
  const income = active.filter((r) => r.type === 'INCOME').reduce((s, r) => s + r.amount, 0)
  const expense = active.filter((r) => r.type === 'EXPENSE').reduce((s, r) => s + r.amount, 0)

  async function run(action: () => Promise<unknown>, close: () => void) {
    try {
      await action()
      setActionError(null)
      reload()
    } catch (e) {
      setActionError(e as Error)
    }
    close()
  }

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Lançamentos fixos</h1>
          <p className="secondary" style={{ margin: '4px 0 0' }}>
            Entradas e saídas que se repetem todo mês, sem data para acabar. Crie em Transações → Nova transação → Repetição “Fixo todo mês”.
          </p>
        </div>
      </div>

      <ErrorAlert error={error ?? actionError ?? lookups.error} />
      {loading && <div className="skeleton" />}

      {data && (
        <div className={`grid grid-3${refreshing ? ' refreshing' : ''}`} style={{ marginBottom: 16 }}>
          <div className="card">
            <div className="stat-label">Entradas fixas por mês</div>
            <div className="stat-value positive">{money(income)}</div>
          </div>
          <div className="card">
            <div className="stat-label">Saídas fixas por mês</div>
            <div className="stat-value">{money(expense)}</div>
          </div>
          <div className="card">
            <div className="stat-label">Sobra depois dos fixos</div>
            <div className={`stat-value ${income - expense >= 0 ? 'positive' : 'negative'}`}>{money(income - expense)}</div>
            <div className="stat-delta">
              {income > 0 ? `${Math.round((expense / income) * 100)}% das entradas fixas já comprometidas` : 'Sem entradas fixas'}
            </div>
          </div>
        </div>
      )}

      {data && data.length === 0 && (
        <div className="card">
          <Empty title="Nenhum lançamento fixo">
            <p>Ao criar uma transação, escolha “Fixo todo mês” e “Sem data para acabar”. Ela aparece aqui e se repete em todos os meses.</p>
          </Empty>
        </div>
      )}

      {active.length > 0 && (
        <div className={`card${refreshing ? ' refreshing' : ''}`}>
          <div className="card-header">
            <div>
              <h2>Ativos</h2>
              <p>Editar muda os lançamentos de hoje em diante; encerrar mantém o histórico.</p>
            </div>
          </div>
          <RecurrenceTable rows={active} renderActions={(r) => (
            <>
              <button className="btn icon" onClick={() => setEditing(r)} aria-label={`Editar ${r.description}`}><IconEdit /></button>
              <button className="btn small" onClick={() => setStopping(r)}>Encerrar</button>
            </>
          )} />
        </div>
      )}

      {ended.length > 0 && (
        <div className={`card${refreshing ? ' refreshing' : ''}`} style={{ marginTop: 16 }}>
          <div className="card-header">
            <div>
              <h2>Encerrados</h2>
              <p>Os lançamentos dos meses em que estavam ativos continuam nas transações.</p>
            </div>
          </div>
          <RecurrenceTable rows={ended} ended renderActions={(r) => (
            <button className="btn icon" onClick={() => setDeleting(r)} aria-label={`Apagar ${r.description}`}><IconTrash /></button>
          )} />
        </div>
      )}

      {editing && (
        <RecurrenceForm
          recurrence={editing}
          categories={lookups.categories.filter((c) => c.type === editing.type)}
          wallets={lookups.wallets}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null)
            reload()
          }}
        />
      )}

      {stopping && (
        <Modal title="Encerrar lançamento fixo" onClose={() => setStopping(null)}>
          <p>
            Encerrar <strong>{stopping.description}</strong> ({money(stopping.amount)} por mês) hoje?
          </p>
          <p className="secondary">Os lançamentos até hoje continuam; os dos próximos meses são removidos.</p>
          <div className="modal-footer">
            <button className="btn" onClick={() => setStopping(null)}>Cancelar</button>
            <button className="btn danger" onClick={() => run(() => api.stopRecurrence(stopping.id), () => setStopping(null))}>
              Encerrar
            </button>
          </div>
        </Modal>
      )}

      {deleting && (
        <Modal title="Apagar lançamento fixo" onClose={() => setDeleting(null)}>
          <p>
            Apagar <strong>{deleting.description}</strong> e <strong>todos</strong> os lançamentos que ele gerou, inclusive os passados?
          </p>
          <p className="secondary">Isso muda o saldo das contas e o histórico dos meses anteriores.</p>
          <div className="modal-footer">
            <button className="btn" onClick={() => setDeleting(null)}>Cancelar</button>
            <button className="btn danger" onClick={() => run(() => api.deleteRecurrence(deleting.id), () => setDeleting(null))}>
              Apagar tudo
            </button>
          </div>
        </Modal>
      )}
    </>
  )
}

function RecurrenceTable({ rows, ended, renderActions }: {
  rows: Recurrence[]
  ended?: boolean
  renderActions: (r: Recurrence) => ReactNode
}) {
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            <th>Descrição</th>
            <th>Categoria</th>
            <th>Conta</th>
            <th>{ended ? 'Período' : 'Próximo'}</th>
            <th className="right">Valor / mês</th>
            <th><span className="visually-hidden">Ações</span></th>
          </tr>
        </thead>
        <tbody>
          {rows.map((r) => (
            <tr key={r.id}>
              <td>{r.description}</td>
              <td>
                <span className="cell-category">
                  <span className="swatch" style={{ background: slotColor(r.category.colorSlot) }} />
                  {r.category.name}
                </span>
              </td>
              <td className="secondary">{r.walletName}</td>
              <td className="num secondary">
                {ended
                  ? `${date(r.startDate)} – ${r.endDate ? date(r.endDate) : ''}`
                  : r.nextDate ? date(r.nextDate) : '—'}
              </td>
              <td className={`amount ${r.type === 'INCOME' ? 'positive' : ''}`}>
                {r.type === 'INCOME' ? '+ ' : '− '}{money(r.amount)}
              </td>
              <td><div className="row-actions">{renderActions(r)}</div></td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

function RecurrenceForm({ recurrence, categories, wallets, onClose, onSaved }: {
  recurrence: Recurrence
  categories: Category[]
  wallets: Wallet[]
  onClose: () => void
  onSaved: () => void
}) {
  const [description, setDescription] = useState(recurrence.description)
  const [amount, setAmount] = useState(moneyInput(recurrence.amount))
  const [categoryId, setCategoryId] = useState(recurrence.category.id)
  const [walletId, setWalletId] = useState(recurrence.walletId)
  const [error, setError] = useState<Error | null>(null)
  const [saving, setSaving] = useState(false)

  async function submit(e: FormEvent) {
    e.preventDefault()
    const parsed = parseMoney(amount)
    if (!description.trim() || !(parsed > 0)) {
      setError(new Error('Informe a descrição e um valor maior que zero.'))
      return
    }
    setSaving(true)
    try {
      await api.updateRecurrence(recurrence.id, {
        description: description.trim(),
        amount: Math.round(parsed * 100) / 100,
        categoryId,
        walletId,
      })
      onSaved()
    } catch (err) {
      setError(err as Error)
      setSaving(false)
    }
  }

  return (
    <Modal title="Editar lançamento fixo" onClose={onClose}>
      <form onSubmit={submit} noValidate>
        <ErrorAlert error={error} />
        <div className="form-grid">
          <div className="field full">
            <label htmlFor="rec-description">Descrição</label>
            <input id="rec-description" className="input" value={description} maxLength={120}
              onChange={(e) => setDescription(e.target.value)} />
          </div>
          <div className="field">
            <label htmlFor="rec-amount">Valor por mês (R$)</label>
            <input id="rec-amount" className="input num" inputMode="decimal" value={amount}
              onChange={(e) => setAmount(e.target.value)} placeholder="0,00" />
          </div>
          <div className="field">
            <label htmlFor="rec-category">Categoria</label>
            <select id="rec-category" className="select" value={categoryId} onChange={(e) => setCategoryId(e.target.value)}>
              {categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
            </select>
          </div>
          <div className="field">
            <label htmlFor="rec-wallet">Conta</label>
            <select id="rec-wallet" className="select" value={walletId} onChange={(e) => setWalletId(e.target.value)}>
              {wallets.map((w) => <option key={w.id} value={w.id}>{w.name}</option>)}
            </select>
          </div>
          <p className="insight full" style={{ margin: 0 }}>
            Vale para os lançamentos de hoje em diante. Os meses anteriores continuam como estão.
          </p>
        </div>
        <div className="modal-footer">
          <button type="button" className="btn" onClick={onClose}>Cancelar</button>
          <button type="submit" className="btn primary" disabled={saving}>{saving ? 'Salvando…' : 'Salvar'}</button>
        </div>
      </form>
    </Modal>
  )
}
