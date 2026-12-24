import { useState, type FormEvent } from 'react'
import { api } from '../api/client'
import type { Category, ColorSlot, TransactionType } from '../api/types'
import { ColorPicker } from '../components/ColorPicker'
import { slotColor } from '../lib/colors'
import { Empty, ErrorAlert } from '../components/Feedback'
import { IconEdit, IconPlus, IconTrash } from '../components/icons'
import { Modal } from '../components/Modal'
import { useAsync } from '../lib/useAsync'

const TITLES: Record<TransactionType, string> = { EXPENSE: 'Saídas', INCOME: 'Entradas' }

export function CategoriesPage() {
  const { data, error, loading, reload } = useAsync(() => api.categories(), [])
  const [editing, setEditing] = useState<Category | TransactionType | null>(null)
  const [actionError, setActionError] = useState<Error | null>(null)

  async function remove(c: Category) {
    if (!confirm(`Apagar a categoria "${c.name}"?`)) return
    try {
      setActionError(null)
      await api.deleteCategory(c.id)
      reload()
    } catch (e) {
      setActionError(e as Error)
    }
  }

  return (
    <>
      <div className="page-header">
        <h1>Categorias</h1>
      </div>
      <ErrorAlert error={error ?? actionError} />
      {loading && <div className="skeleton" />}
      {data && (
        <div className="grid grid-2">
          {(['EXPENSE', 'INCOME'] as const).map((type) => {
            const items = data.filter((c) => c.type === type)
            return (
              <div className="card" key={type}>
                <div className="card-header">
                  <h2>{TITLES[type]}</h2>
                  <button className="btn small" onClick={() => setEditing(type)}><IconPlus /> Nova</button>
                </div>
                {items.length === 0 ? (
                  <Empty title="Nenhuma categoria" />
                ) : (
                  <ul className="list">
                    {items.map((c) => (
                      <li key={c.id}>
                        <span className="cell-category">
                          <span className="swatch" style={{ background: slotColor(c.colorSlot) }} />
                          {c.name}
                        </span>
                        <span className="row-actions">
                          <button className="btn icon" onClick={() => setEditing(c)} aria-label={`Editar ${c.name}`}><IconEdit /></button>
                          <button className="btn icon" onClick={() => remove(c)} aria-label={`Apagar ${c.name}`}><IconTrash /></button>
                        </span>
                      </li>
                    ))}
                  </ul>
                )}
              </div>
            )
          })}
        </div>
      )}
      {editing && (
        <CategoryForm
          category={typeof editing === 'string' ? undefined : editing}
          type={typeof editing === 'string' ? editing : editing.type}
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

function CategoryForm({ category, type, onClose, onSaved }: {
  category?: Category
  type: TransactionType
  onClose: () => void
  onSaved: () => void
}) {
  const [name, setName] = useState(category?.name ?? '')
  const [colorSlot, setColorSlot] = useState<ColorSlot>(category?.colorSlot ?? 1)
  const [error, setError] = useState<Error | null>(null)

  async function submit(e: FormEvent) {
    e.preventDefault()
    if (!name.trim()) {
      setError(new Error('Informe o nome da categoria.'))
      return
    }
    const input = { name: name.trim(), type, colorSlot }
    try {
      if (category) await api.updateCategory(category.id, input)
      else await api.createCategory(input)
      onSaved()
    } catch (err) {
      setError(err as Error)
    }
  }

  return (
    <Modal title={`${category ? 'Editar' : 'Nova'} categoria de ${type === 'EXPENSE' ? 'saída' : 'entrada'}`} onClose={onClose}>
      <form onSubmit={submit} noValidate>
        <ErrorAlert error={error} />
        <div className="stack">
          <div className="field">
            <label htmlFor="cat-name">Nome</label>
            <input id="cat-name" className="input" value={name} onChange={(e) => setName(e.target.value)} maxLength={60} />
          </div>
          <div className="field">
            <label>Cor nos gráficos</label>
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
