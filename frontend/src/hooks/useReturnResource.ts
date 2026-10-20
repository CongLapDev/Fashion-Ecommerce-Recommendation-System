import { useCallback, useEffect, useRef, useState } from 'react'
import { getErrorMessage } from '../utils/errors.js'

export function useReturnResource<T>(load: () => Promise<T>) {
  const generation = useRef(0)
  const [state, setState] = useState<{ loader: typeof load; data: T | null; loading: boolean; error: string }>({
    loader: load, data: null, loading: true, error: '',
  })
  const refresh = useCallback(async () => {
    const current = ++generation.current
    setState({ loader: load, data: null, loading: true, error: '' })
    try {
      const data = await load()
      if (current === generation.current) setState({ loader: load, data, loading: false, error: '' })
    } catch (cause) {
      if (current === generation.current) setState({ loader: load, data: null, loading: false, error: getErrorMessage(cause) })
    }
  }, [load])
  useEffect(() => {
    const pendingRequests = generation
    void refresh()
    return () => { pendingRequests.current++ }
  }, [refresh])
  const current = state.loader === load
  return { data: current ? state.data : null, loading: !current || state.loading, error: current ? state.error : '', refresh }
}
