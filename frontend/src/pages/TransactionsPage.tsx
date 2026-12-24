import { useDeferredValue, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api/client'
import type { ChangeScope, Transaction, TransactionType } from '../api/types'
import { slotColor } from '../lib/colors'
import { Empty, ErrorAlert } from '../components/Feedback'
import { IconDownload, IconEdit, IconPlus, IconTrash } from '../components/icons'
import { Modal } from '../components/Modal'
import { MonthPicker } from '../components/MonthPicker'
import { TransactionForm } from '../components/TransactionForm'
import { date, money } from '../lib/format'
import { defaultDateFor, monthLong } from '../lib/month'
import { useMonth } from '../lib/MonthContext'
import { useAsync } from '../lib/useAsync'
import { useLookups } from '../lib/useLookups'

export function TransactionsPage() {
  const { month } = useMonth()
  const lookups = useLookups()
  const [type, setType] = useState<TransactionType | ''>('')
  const [categoryId, setCategoryId] = useState('')
  const [walletId, setWalletId] = useState('')
  const [search, setSearch] = useState('')
  const deferredSearch = useDeferredValue(search)

  const { data, error, loading, refreshing, reload } = useAsync(
    () => api.transactions(month, { type, categoryId, walletId, search: deferredSearch }),
    [month, type, categoryId, walletId, deferredSearch],
  )

  const [editing, setEditing] = useState<Transaction | 'new' | null>(null)
  const [deleting, setDeleting] = useState<Transaction | null>(null)
  const [actionError, setActionError] = useState<Error | null>(null)

  const income = data?.filter((t) => t.type === 'INCOME').reduce((s, t) => s + t.amount, 0) ?? 0
  const expense = data?.filter((t) => t.type === 'EXPENSE').reduce((s, t) => s + t.amount, 0) ?? 0
  const categoryOptions = lookups.categories.filter((c) => !type || c.type === type)
  const filtered = !!(type || categoryId || walletId || search)

  async function remove(t: Transaction, scope: ChangeScope) {
    try {
      await api.deleteTransaction(t.id, scope)
      setDeleting(null)
      reload()
    } catch (e) {
      setActionError(e as Error)
      setDeleting(null)
    }
  }

  return (
    <>
      <div className="page-header">
        <h1>Transações</h1>
        <div className="actions">
          <MonthPicker />
          <a className="btn" href={api.exportUrl(month)} download>
            <IconDownload /> Exportar CSV
          </a>
          <button className="btn primary" onClick={() => setEditing('new')} disabled={!lookups.loaded}>
            <IconPlus /> Nova transação
          </button>
        </div>
      </div>

      <ErrorAlert error={error ?? lookups.error ?? actionError} />

      <div className="filters" role="search">
        <span className="segmented" role="group" aria-label="Tipo">
          <button aria-pressed={type === ''} onClick={() => setType('')}>Todas</button>
          <button aria-pressed={type === 'EXPENSE'} onClick={() => { setType('EXPENSE'); setCategoryId('') }}>Saídas</button>
          <button aria-pressed={type === 'INCOME'} onClick={() => { setType('INCOME'); setCategoryId('') }}>Entradas</button>
        </span>
        <select className="select" value={categoryId} onChange={(e) => setCategoryId(e.target.value)} aria-label="Categoria">
          <option value="">Todas as categorias</option>
          {categoryOptions.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
        </select>
        {lookups.wallets.length > 1 && (
          <select className="select" value={walletId} onChange={(e) => setWalletId(e.target.value)} aria-label="Conta">
            <option value="">Todas as contas</option>
            {lookups.wallets.map((w) => <option key={w.id} value={w.id}>{w.name}</option>)}
          </select>
        )}
        <input className="input grow" type="search" placeholder="Buscar pela descrição…" value={search}
          onChange={(e) => setSearch(e.target.value)} aria-label="Buscar" />
      </div>

      <div className={`card${refreshing ? ' refreshing' : ''}`}>
        {loading && <div className="skeleton" />}
        {data && data.length === 0 && (
          <Empty title={filtered ? 'Nada encontrado com esses filtros' : `Nenhuma transação em ${monthLong(month)}`}>
            {!filtered && <p>Clique em “Nova transação” para registrar uma entrada ou saída.</p>}
          </Empty>
        )}
        {data && data.length > 0 && (
          <>
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Data</th>
                    <th>Descrição</th>
                    <th>Categoria</th>
                    <th>Conta</th>
                    <th className="right">Valor</th>
                    <th><span className="visually-hidden">Ações</span></th>
                  </tr>
                </thead>
                <tbody>
                  {data.map((t) => (
                    <tr key={t.id}>
                      <td className="num secondary">{date(t.date)}</td>
                      <td>
                        {t.description}
                        {(t.recurrenceId || (t.groupId && !t.installmentTotal)) && <span className="tag">fixa</span>}
                        {t.piggyBankId && <span className="tag" title="Rendimento do cofrinho, calculado com o CDI">automático</span>}
                      </td>
                      <td>
                        <span className="cell-category">
                          <span className="swatch" style={{ background: slotColor(t.category.colorSlot) }} />
                          {t.category.name}
                        </span>
                      </td>
                      <td className="secondary">{t.walletName}</td>
                      <td className={`amount ${t.type === 'INCOME' ? 'positive' : ''}`}>
                        {t.type === 'INCOME' ? '+ ' : '− '}{money(t.amount)}
                      </td>
                      <td>
                        {t.piggyBankId ? (
                          <div className="row-actions">
                            <Link className="btn small" to="/cofrinhos">Ver cofrinho</Link>
                          </div>
                        ) : (
                        <div className="row-actions">
                          <button className="btn icon" onClick={() => setEditing(t)} aria-label={`Editar ${t.description}`}><IconEdit /></button>
                          <button className="btn icon" onClick={() => setDeleting(t)} aria-label={`Apagar ${t.description}`}><IconTrash /></button>
                        </div>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <div className="meter-row" style={{ marginTop: 14, flexWrap: 'wrap' }}>
              <span>{data.length} transaç{data.length === 1 ? 'ão' : 'ões'}{filtered ? ' (filtradas)' : ''}</span>
              <span className="num">
                Entradas <strong className="positive">{money(income)}</strong> · Saídas <strong>{money(expense)}</strong> · Saldo{' '}
                <strong className={income - expense >= 0 ? 'positive' : 'negative'}>{money(income - expense)}</strong>
              </span>
            </div>
          </>
        )}
      </div>

      {editing && (
        <TransactionForm
          categories={lookups.categories}
          wallets={lookups.wallets}
          editing={editing === 'new' ? undefined : editing}
          defaultDate={defaultDateFor(month)}
          defaultType={type || 'EXPENSE'}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null)
            setActionError(null)
            reload()
          }}
        />
      )}

      {deleting && (
        <Modal title="Apagar transação" onClose={() => setDeleting(null)}>
          <p>
            Apagar <strong>{deleting.description}</strong> ({money(deleting.amount)} em {date(deleting.date)})?
          </p>
          {deleting.recurrenceId ? (
            <p className="secondary">
              É um lançamento fixo. “Esta e as próximas” encerra o fixo a partir deste mês; “Todas” apaga também os meses anteriores.
            </p>
          ) : deleting.groupId && (
            <p className="secondary">
              Ela faz parte de um grupo de {deleting.installmentTotal ? 'parcelas' : 'repetições'}. Você pode apagar só esta, esta e as próximas, ou todas.
            </p>
          )}
          <div className="modal-footer">
            <button className="btn" onClick={() => setDeleting(null)}>Cancelar</button>
            {(deleting.recurrenceId || deleting.groupId) && (
              <>
                <button className="btn danger" onClick={() => remove(deleting, 'ALL')}>Todas</button>
                <button className="btn danger" onClick={() => remove(deleting, 'FUTURE')}>Esta e as próximas</button>
              </>
            )}
            <button className="btn primary" onClick={() => remove(deleting, 'SINGLE')}>
              {deleting.recurrenceId || deleting.groupId ? 'Só esta' : 'Apagar'}
            </button>
          </div>
        </Modal>
      )}
    </>
  )
}
