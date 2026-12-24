import { api } from '../api/client'
import { useAsync } from './useAsync'

/** Categorias e contas, usadas nos formulários e filtros. */
export function useLookups() {
  const state = useAsync(() => Promise.all([api.categories(), api.wallets()]), [])
  return {
    categories: state.data?.[0] ?? [],
    wallets: state.data?.[1] ?? [],
    error: state.error,
    loaded: state.data !== undefined,
    reload: state.reload,
  }
}
