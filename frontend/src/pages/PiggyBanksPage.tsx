import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api/client'
import type { ColorSlot, MovementKind, PiggyBank, PiggyBankInput, Wallet } from '../api/types'
import { ColorPicker } from '../components/ColorPicker'
import { Empty, ErrorAlert } from '../components/Feedback'
import { IconEdit, IconPlus, IconTrash } from '../components/icons'
import { Meter } from '../components/Meter'
import { Modal } from '../components/Modal'
import { slotColor } from '../lib/colors'
import { date, money, moneyInput, parseMoney, percent, rate } from '../lib/format'
import { currentMonth, defaultDateFor } from '../lib/month'
import { useAsync } from '../lib/useAsync'
import { useLookups } from '../lib/useLookups'
import { incomeTaxRate, simulate } from '../lib/savings'

export function PiggyBanksPage() {
  const lookups = useLookups()
  const { data, error, loading, refreshing, reload } = useAsync(() => api.piggyBanks(), [])
  const [editing, setEditing] = useState<PiggyBank | 'new' | null>(null)
  const [moving, setMoving] = useState<{ pb: PiggyBank; kind: MovementKind } | null>(null)
  const [statement, setStatement] = useState<PiggyBank | null>(null)
  const [simulating, setSimulating] = useState<PiggyBank | null>(null)
  const [deleting, setDeleting] = useState<PiggyBank | null>(null)
  const [actionError, setActionError] = useState<Error | null>(null)

  const done = (close: () => void) => () => {
    close()
    setActionError(null)
    reload()
  }

  async function remove(pb: PiggyBank) {
    try {
      await api.deletePiggyBank(pb.id)
      done(() => setDeleting(null))()
    } catch (e) {
      setActionError(e as Error)
      setDeleting(null)
    }
  }

  const cdi = data?.cdi

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Cofrinhos</h1>
          <p className="secondary" style={{ margin: '4px 0 0' }}>
            Dinheiro guardado rendendo um percentual do CDI. O rendimento entra sozinho nas suas entradas, todo mês.
          </p>
        </div>
        <button className="btn primary" onClick={() => setEditing('new')} disabled={!lookups.loaded}>
          <IconPlus /> Novo cofrinho
        </button>
      </div>

      <ErrorAlert error={error ?? actionError ?? lookups.error} />
      {loading && <div className="skeleton" />}

      {data && (
        <div className={`grid grid-4${refreshing ? ' refreshing' : ''}`} style={{ marginBottom: 16 }}>
          <div className="card">
            <div className="stat-label">Guardado nos cofrinhos</div>
            <div className="stat-value">{money(data.totalBalance)}</div>
          </div>
          <div className="card">
            <div className="stat-label">Rendimento neste mês</div>
            <div className="stat-value positive">{money(data.yieldThisMonth)}</div>
            <div className="stat-delta">Já somado às entradas do mês</div>
          </div>
          <div className="card">
            <div className="stat-label">Rendimento total</div>
            <div className="stat-value positive">{money(data.totalYield)}</div>
          </div>
          <div className="card">
            <div className="stat-label">CDI hoje</div>
            <div className="stat-value">{rate(cdi?.annualRate)} <span className="secondary" style={{ fontSize: '0.9rem', fontWeight: 500 }}>a.a.</span></div>
            <div className="stat-delta">
              {cdi?.estimated
                ? '! Estimado: o Banco Central não respondeu'
                : cdi?.date ? `Banco Central, taxa de ${date(cdi.date)}` : ''}
            </div>
          </div>
        </div>
      )}

      {data && data.items.length === 0 && (
        <div className="card">
          <Empty title="Nenhum cofrinho ainda">
            <p>
              Crie um cofrinho para a reserva de emergência, a viagem ou o que quiser. Informe quanto ele rende do CDI
              (ex.: 100%) e o rendimento passa a aparecer nas entradas automaticamente.
            </p>
          </Empty>
        </div>
      )}

      {data && data.items.length > 0 && (
        <div className={`grid grid-2${refreshing ? ' refreshing' : ''}`}>
          {data.items.map((pb) => (
            <div className="card" key={pb.id}>
              <div className="card-header">
                <div>
                  <h2 className="cell-category"><span className="swatch" style={{ background: slotColor(pb.colorSlot) }} />{pb.name}</h2>
                  <p>
                    {rate(pb.cdiPercentage)} do CDI · ≈ {rate(pb.effectiveAnnualRate)} a.a. · {pb.walletName}
                  </p>
                </div>
                <div className="row-actions">
                  <button className="btn icon" onClick={() => setEditing(pb)} aria-label={`Editar ${pb.name}`}><IconEdit /></button>
                  <button className="btn icon" onClick={() => setDeleting(pb)} aria-label={`Apagar ${pb.name}`}><IconTrash /></button>
                </div>
              </div>

              <div className="stat-value">{money(pb.balance)}</div>
              <div className="stat-delta">
                {pb.totalYield > 0
                  ? <span className="positive">+ {money(pb.totalYield)} de rendimento</span>
                  : 'Ainda sem rendimento'}
                {pb.since && <> · desde {date(pb.since)}</>}
              </div>

              {pb.targetAmount != null && (
                <div style={{ marginTop: 12 }}>
                  <Meter percentage={pb.targetPercentage} color={slotColor(pb.colorSlot)} label={`Objetivo de ${pb.name}`} />
                  <div className="meter-row">
                    <span className="num">{percent(pb.targetPercentage)} do objetivo</span>
                    <span>
                      {pb.balance >= pb.targetAmount ? '✓ Objetivo alcançado' : `Faltam ${money(pb.targetAmount - pb.balance)} de ${money(pb.targetAmount)}`}
                    </span>
                  </div>
                </div>
              )}

              <dl className="figures">
                <div><dt>Você colocou</dt><dd>{money(pb.invested)}</dd></div>
                <div><dt>Rendeu neste mês</dt><dd className="positive">{money(pb.yieldThisMonth)}</dd></div>
                <div><dt>Em 12 meses (sem novos depósitos)</dt><dd>{money(pb.projectedIn12Months)}</dd></div>
                <div><dt>Rende por mês hoje</dt><dd>≈ {money(simulate(pb.balance, 0, pb.effectiveAnnualRate, 1).yield)}</dd></div>
              </dl>
              {pb.estimated && (
                <p className="insight" style={{ marginTop: 0 }}>! Parte do rendimento usa CDI estimado; será corrigido quando o Banco Central responder.</p>
              )}

              <div className="modal-footer" style={{ justifyContent: 'flex-start', marginTop: 8 }}>
                <button className="btn small primary" onClick={() => setMoving({ pb, kind: 'DEPOSIT' })}>Guardar</button>
                <button className="btn small" onClick={() => setMoving({ pb, kind: 'WITHDRAWAL' })} disabled={pb.balance <= 0}>Resgatar</button>
                <button className="btn small" onClick={() => setSimulating(pb)}>Simular</button>
                <button className="btn small" onClick={() => setStatement(pb)}>Extrato</button>
              </div>
            </div>
          ))}
        </div>
      )}

      {data && data.items.length > 0 && (
        <p className="insight">
          Os rendimentos aparecem em <Link to="/transacoes">Transações</Link> como entradas da categoria “Rendimentos”, uma por mês
          (o mês atual vai sendo atualizado dia a dia). O valor é bruto: em CDBs e caixinhas o IR é descontado só no resgate.
        </p>
      )}

      {editing && (
        <PiggyBankForm
          piggyBank={editing === 'new' ? undefined : editing}
          wallets={lookups.wallets}
          onClose={() => setEditing(null)}
          onSaved={done(() => setEditing(null))}
        />
      )}
      {moving && (
        <MovementForm
          {...moving}
          onClose={() => setMoving(null)}
          onSaved={done(() => setMoving(null))}
        />
      )}
      {statement && <Statement pb={statement} onClose={() => setStatement(null)} onChanged={reload} />}
      {simulating && <Simulator pb={simulating} onClose={() => setSimulating(null)} />}
      {deleting && (
        <Modal title="Apagar cofrinho" onClose={() => setDeleting(null)}>
          <p>Apagar <strong>{deleting.name}</strong> ({money(deleting.balance)})?</p>
          <p className="secondary">
            Somem também os depósitos, os resgates e as entradas de rendimento que ele gerou ({money(deleting.totalYield)}),
            inclusive de meses anteriores. Se quiser manter o histórico, resgate o saldo em vez de apagar.
          </p>
          <div className="modal-footer">
            <button className="btn" onClick={() => setDeleting(null)}>Cancelar</button>
            <button className="btn danger" onClick={() => remove(deleting)}>Apagar tudo</button>
          </div>
        </Modal>
      )}
    </>
  )
}

function PiggyBankForm({ piggyBank, wallets, onClose, onSaved }: {
  piggyBank?: PiggyBank
  wallets: Wallet[]
  onClose: () => void
  onSaved: () => void
}) {
  const [name, setName] = useState(piggyBank?.name ?? '')
  const [walletId, setWalletId] = useState(piggyBank?.walletId ?? wallets[0]?.id ?? '')
  const [cdiPercentage, setCdiPercentage] = useState(piggyBank ? String(piggyBank.cdiPercentage).replace('.', ',') : '100')
  const [colorSlot, setColorSlot] = useState<ColorSlot>(piggyBank?.colorSlot ?? 3)
  const [target, setTarget] = useState(piggyBank?.targetAmount != null ? moneyInput(piggyBank.targetAmount) : '')
  const [initialAmount, setInitialAmount] = useState('')
  const [initialDate, setInitialDate] = useState(defaultDateFor(currentMonth()))
  const [fromWallet, setFromWallet] = useState(true)
  const [error, setError] = useState<Error | null>(null)
  const [saving, setSaving] = useState(false)

  async function submit(e: FormEvent) {
    e.preventDefault()
    const pct = parseMoney(cdiPercentage)
    const targetAmount = target.trim() ? parseMoney(target) : null
    const initial = initialAmount.trim() ? parseMoney(initialAmount) : 0
    if (!name.trim()) return setError(new Error('Dê um nome ao cofrinho.'))
    if (!(pct >= 1 && pct <= 300)) return setError(new Error('O percentual do CDI deve ficar entre 1% e 300%.'))
    if (targetAmount != null && !(targetAmount > 0)) return setError(new Error('O objetivo deve ser maior que zero.'))
    if (!(initial >= 0)) return setError(new Error('Valor inicial inválido.'))
    const input: PiggyBankInput = {
      name: name.trim(), walletId, cdiPercentage: pct, colorSlot, targetAmount,
      ...(piggyBank ? {} : { initialAmount: Math.round(initial * 100) / 100, initialDate, fromWallet }),
    }
    setSaving(true)
    try {
      if (piggyBank) await api.updatePiggyBank(piggyBank.id, input)
      else await api.createPiggyBank(input)
      onSaved()
    } catch (err) {
      setError(err as Error)
      setSaving(false)
    }
  }

  const walletName = wallets.find((w) => w.id === walletId)?.name ?? 'conta'

  return (
    <Modal title={piggyBank ? 'Editar cofrinho' : 'Novo cofrinho'} onClose={onClose}>
      <form onSubmit={submit} noValidate>
        <ErrorAlert error={error} />
        <div className="form-grid">
          <div className="field full">
            <label htmlFor="pb-name">Nome</label>
            <input id="pb-name" className="input" value={name} maxLength={60} onChange={(e) => setName(e.target.value)}
              placeholder="Ex.: Reserva de emergência" />
          </div>
          <div className="field">
            <label htmlFor="pb-cdi">Rende (% do CDI)</label>
            <input id="pb-cdi" className="input num" inputMode="decimal" value={cdiPercentage}
              onChange={(e) => setCdiPercentage(e.target.value)} placeholder="100" />
          </div>
          <div className="field">
            <label htmlFor="pb-wallet">Conta do cofrinho</label>
            <select id="pb-wallet" className="select" value={walletId} onChange={(e) => setWalletId(e.target.value)}>
              {wallets.map((w) => <option key={w.id} value={w.id}>{w.name}</option>)}
            </select>
          </div>
          <div className="field">
            <label htmlFor="pb-target">Objetivo (opcional, R$)</label>
            <input id="pb-target" className="input num" inputMode="decimal" value={target}
              onChange={(e) => setTarget(e.target.value)} placeholder="Ex.: 10.000,00" />
          </div>
          {!piggyBank && (
            <>
              <div className="field">
                <label htmlFor="pb-initial">Já tem guardado (R$)</label>
                <input id="pb-initial" className="input num" inputMode="decimal" value={initialAmount}
                  onChange={(e) => setInitialAmount(e.target.value)} placeholder="0,00" />
              </div>
              <div className="field">
                <label htmlFor="pb-date">Guardado desde</label>
                <input id="pb-date" type="date" className="input" value={initialDate} max={defaultDateFor(currentMonth())}
                  onChange={(e) => setInitialDate(e.target.value)} />
              </div>
              <label className="check full">
                <input type="checkbox" checked={fromWallet} onChange={(e) => setFromWallet(e.target.checked)} />
                <span>Tirar esse valor do saldo de {walletName} <span className="secondary">(desmarque se o dinheiro já estava guardado fora das contas)</span></span>
              </label>
            </>
          )}
          <div className="field full">
            <label>Cor</label>
            <ColorPicker value={colorSlot} onChange={setColorSlot} />
          </div>
          <p className="insight full" style={{ margin: 0 }}>
            {piggyBank
              ? 'Mudar o percentual do CDI vale de hoje em diante; o rendimento que já passou não muda.'
              : 'Com uma data passada, o rendimento desde aquele dia é calculado com o CDI real de cada dia.'}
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

function MovementForm({ pb, kind, onClose, onSaved }: { pb: PiggyBank; kind: MovementKind; onClose: () => void; onSaved: () => void }) {
  const deposit = kind === 'DEPOSIT'
  const [value, setValue] = useState('')
  const [day, setDay] = useState(defaultDateFor(currentMonth()))
  const [fromWallet, setFromWallet] = useState(true)
  const [error, setError] = useState<Error | null>(null)
  const [saving, setSaving] = useState(false)

  async function submit(e: FormEvent) {
    e.preventDefault()
    const amount = parseMoney(value)
    if (!(amount > 0)) return setError(new Error('Informe um valor maior que zero.'))
    setSaving(true)
    try {
      await api.addPiggyMovement(pb.id, { kind, amount: Math.round(amount * 100) / 100, date: day, fromWallet })
      onSaved()
    } catch (err) {
      setError(err as Error)
      setSaving(false)
    }
  }

  return (
    <Modal title={`${deposit ? 'Guardar em' : 'Resgatar de'} "${pb.name}"`} onClose={onClose}>
      <form onSubmit={submit} noValidate>
        <ErrorAlert error={error} />
        <div className="form-grid">
          <div className="field">
            <label htmlFor="mv-amount">Valor (R$)</label>
            <input id="mv-amount" className="input num" inputMode="decimal" value={value} onChange={(e) => setValue(e.target.value)} placeholder="0,00" />
          </div>
          <div className="field">
            <label htmlFor="mv-date">Data</label>
            <input id="mv-date" type="date" className="input" value={day} max={defaultDateFor(currentMonth())} onChange={(e) => setDay(e.target.value)} />
          </div>
          <label className="check full">
            <input type="checkbox" checked={fromWallet} onChange={(e) => setFromWallet(e.target.checked)} />
            <span>{deposit ? `Tirar do saldo de ${pb.walletName}` : `Devolver para o saldo de ${pb.walletName}`}</span>
          </label>
        </div>
        <p className="insight">
          {deposit
            ? 'Guardar não conta como saída do mês: o dinheiro continua seu, só muda de lugar.'
            : `Saldo do cofrinho: ${money(pb.balance)}. Resgatar não conta como entrada do mês.`}
        </p>
        <div className="modal-footer">
          <button type="button" className="btn" onClick={onClose}>Cancelar</button>
          <button type="submit" className="btn primary" disabled={saving}>{deposit ? 'Guardar' : 'Resgatar'}</button>
        </div>
      </form>
    </Modal>
  )
}

function Statement({ pb, onClose, onChanged }: { pb: PiggyBank; onClose: () => void; onChanged: () => void }) {
  const { data, error, reload } = useAsync(() => api.piggyMovements(pb.id), [pb.id])
  const [actionError, setActionError] = useState<Error | null>(null)

  async function remove(movementId: string) {
    try {
      await api.deletePiggyMovement(pb.id, movementId)
      setActionError(null)
      reload()
      onChanged()
    } catch (e) {
      setActionError(e as Error)
    }
  }

  return (
    <Modal title={`Extrato de "${pb.name}"`} onClose={onClose}>
      <ErrorAlert error={error ?? actionError} />
      {data && data.length === 0 && <p className="secondary">Nenhum depósito ainda.</p>}
      {data && data.length > 0 && (
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>Data</th><th>Movimento</th><th className="right">Valor</th><th><span className="visually-hidden">Ações</span></th></tr>
            </thead>
            <tbody>
              {data.map((m) => (
                <tr key={m.id}>
                  <td className="num secondary">{date(m.date)}</td>
                  <td>
                    {m.kind === 'DEPOSIT' ? 'Guardou' : 'Resgatou'}
                    {m.fromWallet && <span className="tag">{m.kind === 'DEPOSIT' ? 'da conta' : 'para a conta'}</span>}
                  </td>
                  <td className={`amount ${m.kind === 'DEPOSIT' ? 'positive' : ''}`}>{m.kind === 'DEPOSIT' ? '+ ' : '− '}{money(m.amount)}</td>
                  <td>
                    <div className="row-actions">
                      <button className="btn icon" onClick={() => remove(m.id)} aria-label={`Apagar movimento de ${date(m.date)}`}><IconTrash /></button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <p className="insight">Os rendimentos mensais estão em Transações (categoria “Rendimentos”) e são recalculados se você mudar o extrato.</p>
      <div className="modal-footer">
        <button className="btn" onClick={onClose}>Fechar</button>
      </div>
    </Modal>
  )
}

function Simulator({ pb, onClose }: { pb: PiggyBank; onClose: () => void }) {
  const [monthly, setMonthly] = useState('')
  const [months, setMonths] = useState('12')
  const n = Math.max(1, Math.min(600, Math.round(Number(months) || 0)))
  const deposit = parseMoney(monthly) || 0
  const result = simulate(pb.balance, deposit, pb.effectiveAnnualRate, n)
  const ir = incomeTaxRate(n)
  const net = result.final - result.yield * ir
  const needed = pb.targetAmount != null && pb.balance < pb.targetAmount
    ? monthsToReach(pb.balance, deposit, pb.effectiveAnnualRate, pb.targetAmount)
    : null

  return (
    <Modal title={`Simular "${pb.name}"`} onClose={onClose}>
      <div className="form-grid">
        <div className="field">
          <label htmlFor="sim-monthly">Guardar por mês (R$)</label>
          <input id="sim-monthly" className="input num" inputMode="decimal" value={monthly} onChange={(e) => setMonthly(e.target.value)} placeholder="0,00" />
        </div>
        <div className="field">
          <label htmlFor="sim-months">Por quantos meses</label>
          <input id="sim-months" type="number" min={1} max={600} className="input num" value={months} onChange={(e) => setMonths(e.target.value)} />
        </div>
      </div>
      <dl className="figures">
        <div><dt>Saldo em {n} {n === 1 ? 'mês' : 'meses'}</dt><dd>{money(result.final)}</dd></div>
        <div><dt>Você terá colocado</dt><dd>{money(result.contributed)}</dd></div>
        <div><dt>Rendimento bruto</dt><dd className="positive">{money(result.yield)}</dd></div>
        <div><dt>Líquido estimado (IR {percent(ir * 100)})</dt><dd>{money(net)}</dd></div>
      </dl>
      {needed != null && (
        <p className="insight">
          {needed === Infinity
            ? `Sem novos depósitos, leva muito tempo para chegar a ${money(pb.targetAmount!)}. Tente guardar um valor por mês.`
            : `Nesse ritmo, o objetivo de ${money(pb.targetAmount!)} chega em ${needed} ${needed === 1 ? 'mês' : 'meses'}.`}
        </p>
      )}
      <p className="insight">
        Usa {rate(pb.cdiPercentage)} do CDI de hoje (≈ {rate(pb.effectiveAnnualRate)} a.a.) como se ele não mudasse. O IR segue a
        tabela regressiva de renda fixa (22,5% até 6 meses, 20% até 1 ano, 17,5% até 2 anos, 15% depois); poupança, LCI e LCA são isentas.
      </p>
      <div className="modal-footer">
        <button className="btn" onClick={onClose}>Fechar</button>
      </div>
    </Modal>
  )
}

function monthsToReach(balance: number, deposit: number, annualRate: number, target: number): number {
  for (let n = 1; n <= 600; n++) {
    if (simulate(balance, deposit, annualRate, n).final >= target) return n
  }
  return Infinity
}
