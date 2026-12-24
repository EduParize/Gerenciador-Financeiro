import { useCallback, useEffect, useRef, useState } from 'react'

interface AsyncState<T> {
  data: T | undefined
  error: Error | undefined
  /** true só no primeiro carregamento; em recargas os dados anteriores continuam na tela. */
  loading: boolean
  refreshing: boolean
  reload: () => void
}

/** Executa `load` sempre que `deps` mudam. Respostas atrasadas de chamadas antigas são descartadas. */
export function useAsync<T>(load: () => Promise<T>, deps: unknown[]): AsyncState<T> {
  const [data, setData] = useState<T>()
  const [error, setError] = useState<Error>()
  const [pending, setPending] = useState(true)
  const [tick, setTick] = useState(0)
  const callId = useRef(0)

  const stableLoad = useCallback(load, deps)

  useEffect(() => {
    const id = ++callId.current
    setPending(true)
    stableLoad()
      .then((result) => {
        if (id !== callId.current) return
        setData(result)
        setError(undefined)
      })
      .catch((e: Error) => {
        if (id === callId.current) setError(e)
      })
      .finally(() => {
        if (id === callId.current) setPending(false)
      })
  }, [stableLoad, tick])

  const reload = useCallback(() => setTick((t) => t + 1), [])

  return { data, error, loading: pending && data === undefined, refreshing: pending && data !== undefined, reload }
}
