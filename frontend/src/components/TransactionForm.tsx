import { useState, type FormEvent, type ReactNode } from 'react'
import { api, ApiError } from '../api/client'
import type { Category, ChangeScope, RepeatMode, Transaction, TransactionType, Wallet } from '../api/types'
import { money, moneyInput, parseMoney } from '../lib/format'
import { ErrorAlert } from './Feedback'
import { Modal } from './Modal'

interface Props {
  categories: Category[]
  wallets: Wallet[]
  /** Transação a editar; sem ela, cria uma nova. */
  editing?: Transaction
  defaultDate: string
  defaultType?: TransactionType
  onClose: () => void
  onSaved: () => void
}

export function TransactionForm({ categories, wallets, editing, defaultDate, defaultType = 'EXPENSE', onClose, onSaved }: Props) {
  const [type, setType] = useState<TransactionType>(editing?.type ?? defaultType)
  const [description, setDescription] = useState(editing?.description ?? '')
  const [amount, setAmount] = useState(editing ? moneyInput(editing.amount) : '')
  const [date, setDate] = useState(editing?.date ?? defaultDate)
  const [categoryId, setCategoryId] = useState(editing?.category.id ?? '')
  const [walletId, setWalletId] = useState(editing?.walletId ?? wallets[0]?.id ?? '')
  /** MONTHLY = "fixo todo mês"; a duração decide se vira FIXED (sem fim) ou RECURRING (N meses). */
  const [repeatKind, setRepeatKind] = useState<'NONE' | 'INSTALLMENT' | 'MONTHLY'>('NONE')
  const [openEnded, setOpenEnded] = useState(true)
  const [repeatCount, setRepeatCount] = useState('2')
  const [scope, setScope] = useState<ChangeScope>('SINGLE')
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})
  const [error, setError] = useState<Error | null>(null)
  const [saving, setSaving] = useState(false)

  const options = categories.filter((c) => c.type === type)
  const selectedCategory = options.some((c) => c.id === categoryId) ? categoryId : ''
  const parsedAmount = parseMoney(amount)
  const count = Number(repeatCount)
  const repeatMode: RepeatMode =
    repeatKind === 'INSTALLMENT' ? 'INSTALLMENT' : repeatKind === 'MONTHLY' ? (openEnded ? 'FIXED' : 'RECURRING') : 'NONE'
  const needsCount = repeatMode === 'INSTALLMENT' || repeatMode === 'RECURRING'
  const isFixed = !!editing?.recurrenceId

  function changeType(next: TransactionType) {
    setType(next)
    setCategoryId('')
  }

  function validate(): Record<string, string> {
    const errors: Record<string, string> = {}
    if (!description.trim()) errors.description = 'Informe uma descrição'
    if (!(parsedAmount > 0)) errors.amount = 'Informe um valor maior que zero'
    if (!date) errors.date = 'Informe a data'
    if (!selectedCategory) errors.categoryId = 'Escolha uma categoria'
    if (!walletId) errors.walletId = 'Escolha uma conta'
    if (needsCount && !(Number.isInteger(count) && count >= 2 && count <= 120)) {
      errors.repeatCount = 'Entre 2 e 120 meses'
    }
    return errors
  }

  async function submit(e: FormEvent) {
    e.preventDefault()
    const errors = validate()
    setFieldErrors(errors)
    if (Object.keys(errors).length) return
    setSaving(true)
    setError(null)
    const input = {
      type,
      description: description.trim(),
      amount: Math.round(parsedAmount * 100) / 100,
      date,
      categoryId: selectedCategory,
      walletId,
      ...(editing || repeatMode === 'NONE' ? {} : { repeatMode, ...(needsCount ? { repeatCount: count } : {}) }),
    }
    try {
      if (editing) await api.updateTransaction(editing.id, input, isFixed ? scope : 'SINGLE')
      else await api.createTransaction(input)
      onSaved()
    } catch (err) {
      if (err instanceof ApiError) setFieldErrors(err.fields)
      setError(err as Error)
      setSaving(false)
    }
  }

  const preview =
    repeatMode === 'INSTALLMENT' && parsedAmount > 0 && count >= 2
      ? `${count}x de ~${money(Math.floor((parsedAmount / count) * 100) / 100)} (total ${money(parsedAmount)})`
      : repeatMode === 'RECURRING' && parsedAmount > 0 && count >= 2
        ? `${money(parsedAmount)} por mês durante ${count} meses (total ${money(parsedAmount * count)})`
        : repeatMode === 'FIXED' && parsedAmount > 0
          ? `${money(parsedAmount)} todo mês, sem data para acabar. Dá para encerrar quando quiser em Lançamentos fixos.`
          : null

  return (
    <Modal title={editing ? 'Editar transação' : 'Nova transação'} onClose={onClose}>
      <form onSubmit={submit} noValidate>
        <ErrorAlert error={error} />
        <div className="form-grid">
          <div className="field full">
            <span className="segmented" role="group" aria-label="Tipo">
              <button type="button" aria-pressed={type === 'EXPENSE'} onClick={() => changeType('EXPENSE')}>Saída</button>
              <button type="button" aria-pressed={type === 'INCOME'} onClick={() => changeType('INCOME')}>Entrada</button>
            </span>
          </div>

          <Field id="description" label="Descrição" error={fieldErrors.description} full>
            <input id="description" className={`input${fieldErrors.description ? ' invalid' : ''}`} value={description}
              onChange={(e) => setDescription(e.target.value)} maxLength={120}
              placeholder={type === 'EXPENSE' ? 'Ex.: Mercado' : 'Ex.: Salário'} />
          </Field>

          <Field id="amount" label={repeatMode === 'INSTALLMENT' ? 'Valor total (R$)' : 'Valor (R$)'} error={fieldErrors.amount}>
            <input id="amount" className={`input num${fieldErrors.amount ? ' invalid' : ''}`} inputMode="decimal" value={amount}
              onChange={(e) => setAmount(e.target.value)} placeholder="0,00" />
          </Field>

          <Field id="date" label={repeatMode === 'NONE' || editing ? 'Data' : 'Data da 1ª'} error={fieldErrors.date}>
            <input id="date" type="date" className="input" value={date} onChange={(e) => setDate(e.target.value)} />
          </Field>

          <Field id="category" label="Categoria" error={fieldErrors.categoryId}>
            <select id="category" className="select" value={selectedCategory} onChange={(e) => setCategoryId(e.target.value)}>
              <option value="">Selecione…</option>
              {options.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
            </select>
          </Field>

          <Field id="wallet" label="Conta" error={fieldErrors.walletId}>
            <select id="wallet" className="select" value={walletId} onChange={(e) => setWalletId(e.target.value)}>
              {wallets.map((w) => <option key={w.id} value={w.id}>{w.name}</option>)}
            </select>
          </Field>

          {!editing && (
            <>
              <Field id="repeat" label="Repetição">
                <select id="repeat" className="select" value={repeatKind}
                  onChange={(e) => setRepeatKind(e.target.value as typeof repeatKind)}>
                  <option value="NONE">Não se repete</option>
                  <option value="MONTHLY">Fixo todo mês</option>
                  <option value="INSTALLMENT">Parcelado</option>
                </select>
              </Field>
              {repeatKind === 'MONTHLY' && (
                <Field id="duration" label="Duração">
                  <select id="duration" className="select" value={openEnded ? 'open' : 'count'}
                    onChange={(e) => setOpenEnded(e.target.value === 'open')}>
                    <option value="open">Sem data para acabar</option>
                    <option value="count">Por um número de meses</option>
                  </select>
                </Field>
              )}
              {needsCount && (
                <Field id="repeatCount" label={repeatMode === 'INSTALLMENT' ? 'Parcelas' : 'Por quantos meses'} error={fieldErrors.repeatCount}>
                  <input id="repeatCount" type="number" min={2} max={120} className="input num" value={repeatCount}
                    onChange={(e) => setRepeatCount(e.target.value)} />
                </Field>
              )}
              {preview && <p className="insight full" style={{ margin: 0 }}>{preview}</p>}
            </>
          )}
          {isFixed && (
            <>
              <Field id="scope" label="Aplicar a alteração em" full>
                <select id="scope" className="select" value={scope} onChange={(e) => setScope(e.target.value as ChangeScope)}>
                  <option value="SINGLE">Só esta</option>
                  <option value="FUTURE">Esta e as próximas</option>
                  <option value="ALL">Todas, inclusive as anteriores</option>
                </select>
              </Field>
              <p className="insight full" style={{ margin: 0 }}>
                {scope === 'SINGLE'
                  ? 'Lançamento fixo: só este mês muda; os próximos continuam como estão.'
                  : 'Descrição, valor, categoria e conta passam a valer para o fixo. A data muda só nesta.'}
              </p>
            </>
          )}
          {editing?.groupId && !isFixed && (
            <p className="insight full" style={{ margin: 0 }}>
              Esta transação faz parte de um grupo ({editing.installmentTotal ? 'parcelas' : 'repetição por meses'}). A edição altera só esta.
            </p>
          )}
        </div>
        <div className="modal-footer">
          <button type="button" className="btn" onClick={onClose}>Cancelar</button>
          <button type="submit" className="btn primary" disabled={saving}>{saving ? 'Salvando…' : 'Salvar'}</button>
        </div>
      </form>
    </Modal>
  )
}

function Field({ id, label, error, full, children }: { id: string; label: string; error?: string; full?: boolean; children: ReactNode }) {
  return (
    <div className={`field${full ? ' full' : ''}`}>
      <label htmlFor={id}>{label}</label>
      {children}
      {error && <span className="field-error">{error}</span>}
    </div>
  )
}
