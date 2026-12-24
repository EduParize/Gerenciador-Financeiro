import { useState, type FormEvent } from 'react'
import { api } from '../api/client'
import type { Wallet } from '../api/types'
import { Empty, ErrorAlert } from '../components/Feedback'
import { IconEdit, IconPlus, IconTrash } from '../components/icons'
import { Modal } from '../components/Modal'
import { money, moneyInput, parseMoney } from '../lib/format'
import { useAsync } from '../lib/useAsync'

export function WalletsPage() {
  const { data, error, loading, reload } = useAsync(() => api.wallets(), [])
  const [editing, setEditing] = useState<Wallet | 'new' | null>(null)
  const [actionError, setActionError] = useState<Error | null>(null)
  const total = data?.reduce((s, w) => s + w.balance, 0) ?? 0

  async function remove(w: Wallet) {
    if (!confirm(`Apagar a conta "${w.name}"?`)) return
    try {
      setActionError(null)
      await api.deleteWallet(w.id)
      reload()
    } catch (e) {
      setActionError(e as Error)
    }
  }

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Contas</h1>
          <p className="secondary" style={{ margin: '4px 0 0' }}>Onde seu dinheiro está: conta corrente, poupança, carteira…</p>
        </div>
        <button className="btn primary" onClick={() => setEditing('new')}><IconPlus /> Nova conta</button>
      </div>
      <ErrorAlert error={error ?? actionError} />
      {loading && <div className="skeleton" />}
      {data && (
        <div className="card">
          {data.length === 0 ? (
            <Empty title="Nenhuma conta" />
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Conta</th>
                    <th className="right">Saldo inicial</th>
                    <th className="right">Saldo atual</th>
                    <th><span className="visually-hidden">Ações</span></th>
                  </tr>
                </thead>
                <tbody>
                  {data.map((w) => (
                    <tr key={w.id}>
                      <td>
                        <div style={{ fontWeight: 500 }}>{w.name}</div>
                        {w.description && <div className="muted" style={{ fontSize: '0.8rem' }}>{w.description}</div>}
                      </td>
                      <td className="amount secondary">{money(w.initialBalance)}</td>
                      <td className={`amount ${w.balance < 0 ? 'negative' : ''}`}>{money(w.balance)}</td>
                      <td>
                        <div className="row-actions">
                          <button className="btn icon" onClick={() => setEditing(w)} aria-label={`Editar ${w.name}`}><IconEdit /></button>
                          <button className="btn icon" onClick={() => remove(w)} aria-label={`Apagar ${w.name}`}><IconTrash /></button>
                        </div>
                      </td>
                    </tr>
                  ))}
                  <tr>
                    <td><strong>Total</strong></td>
                    <td />
                    <td className={`amount ${total < 0 ? 'negative' : ''}`}><strong>{money(total)}</strong></td>
                    <td />
                  </tr>
                </tbody>
              </table>
            </div>
          )}
          <p className="insight">O saldo atual considera transações até hoje; parcelas e lançamentos futuros entram na data deles.</p>
        </div>
      )}
      {editing && (
        <WalletForm
          wallet={editing === 'new' ? undefined : editing}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null)
            reload()
          }}
        />
      )}
    </>
  )
}

function WalletForm({ wallet, onClose, onSaved }: { wallet?: Wallet; onClose: () => void; onSaved: () => void }) {
  const [name, setName] = useState(wallet?.name ?? '')
  const [description, setDescription] = useState(wallet?.description ?? '')
  const [initial, setInitial] = useState(wallet ? moneyInput(wallet.initialBalance) : '0,00')
  const [error, setError] = useState<Error | null>(null)

  async function submit(e: FormEvent) {
    e.preventDefault()
    const initialBalance = parseMoney(initial)
    if (!name.trim() || Number.isNaN(initialBalance)) {
      setError(new Error('Informe o nome e um saldo inicial válido.'))
      return
    }
    const input = { name: name.trim(), description: description.trim() || null, initialBalance }
    try {
      if (wallet) await api.updateWallet(wallet.id, input)
      else await api.createWallet(input)
      onSaved()
    } catch (err) {
      setError(err as Error)
    }
  }

  return (
    <Modal title={wallet ? 'Editar conta' : 'Nova conta'} onClose={onClose}>
      <form onSubmit={submit} noValidate>
        <ErrorAlert error={error} />
        <div className="form-grid">
          <div className="field full">
            <label htmlFor="w-name">Nome</label>
            <input id="w-name" className="input" value={name} onChange={(e) => setName(e.target.value)} maxLength={60} placeholder="Ex.: Nubank" />
          </div>
          <div className="field">
            <label htmlFor="w-desc">Descrição (opcional)</label>
            <input id="w-desc" className="input" value={description} onChange={(e) => setDescription(e.target.value)} maxLength={255} />
          </div>
          <div className="field">
            <label htmlFor="w-initial">Saldo inicial (R$)</label>
            <input id="w-initial" className="input num" inputMode="decimal" value={initial} onChange={(e) => setInitial(e.target.value)} />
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
