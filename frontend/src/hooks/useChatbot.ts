import { useCallback, useEffect, useRef, useState } from 'react'
import { ApiError, subscribeAuthEvents } from '../api/client'
import { streamChat, isChatResult, type ChatRequest, type ChatResult } from '../api/chatbot'
import { readSse } from '../utils/sse'
import { getErrorMessage } from '../utils/errors.js'

type Session = { sessionId: string; token: string }
export type ChatTurn = { request: ChatRequest; result?: ChatResult }
function session(identity: string): Session {
  const key = `hcl-chat:${identity}`
  try {
    const existing = JSON.parse(sessionStorage.getItem(key) ?? 'null') as Session | null
    if (existing?.sessionId && existing?.token) return existing
  } catch { /* Restricted storage: retain the session in memory. */ }
  const next = { sessionId: crypto.randomUUID(), token: crypto.randomUUID() }
  try { sessionStorage.setItem(key, JSON.stringify(next)) } catch { /* optional persistence */ }
  return next
}

export function useChatbot(identity: string) {
  const currentSession = useRef<Session>()
  const controller = useRef<AbortController>()
  const generation = useRef(0)
  const pending = useRef<ChatRequest>()
  const retryMode = useRef<'recover' | 'new'>('recover')
  const [turns, setTurns] = useState<ChatTurn[]>([])
  const [busy, setBusy] = useState(false)
  const [status, setStatus] = useState('')
  const [error, setError] = useState('')
  const cancelRequest = useCallback(() => {
    generation.current++; controller.current?.abort(); controller.current = undefined
  }, [])
  const stop = useCallback(() => {
    cancelRequest()
    setBusy(false); setStatus('')
    if (pending.current) setError(getErrorMessage(new ApiError(0, 'CHAT_CANCELLED')))
  }, [cancelRequest])
  const reset = useCallback(() => {
    stop()
    try { sessionStorage.removeItem(`hcl-chat:${identity}`) } catch { /* optional persistence */ }
    currentSession.current = undefined; pending.current = undefined
    setTurns([]); setError('')
  }, [identity, stop])
  useEffect(() => {
    currentSession.current = session(identity)
    setTurns([]); setError(''); setBusy(false); setStatus(''); pending.current = undefined
    const unsubscribe = subscribeAuthEvents(event => {
      if (['LOGOUT_STARTED', 'LOGOUT', 'SESSION_EXPIRED'].includes(event.type)) reset()
    })
    return () => { cancelRequest(); unsubscribe() }
  }, [identity, reset, cancelRequest])

  const run = async (request: ChatRequest) => {
    if (controller.current) return
    const active = new AbortController(); controller.current = active
    const version = ++generation.current
    pending.current = request; setBusy(true); setError(''); setStatus('Mình đang chọn mẫu phù hợp…')
    retryMode.current = 'recover'
    let staged: ChatResult | undefined, completed = false
    let terminalError = false
    const timeout = setTimeout(() => active.abort(), 90_000)
    try {
      const credentials = currentSession.current ??= session(identity)
      const response = await streamChat(request, credentials.token, active.signal)
      await readSse(response, active.signal, event => {
        if (version !== generation.current || completed || !['status', 'result', 'error', 'done'].includes(event.event)) return
        const data: unknown = JSON.parse(event.data)
        if (event.event === 'status') {
          if (data && typeof data === 'object' && 'message' in data && typeof data.message === 'string') setStatus(data.message)
        } else if (event.event === 'result') {
          if (!isChatResult(data) || data.sessionId !== request.sessionId || data.turnId !== request.turnId) throw new ApiError(502, 'CHAT_INVALID_RESPONSE')
          staged = data
        } else if (event.event === 'error') {
          const code = data && typeof data === 'object' && 'code' in data && typeof data.code === 'string' ? data.code : 'CHAT_UNAVAILABLE'
          terminalError = code !== 'CHAT_BUSY'
          throw new ApiError(503, code)
        } else if (event.event === 'done') {
          if (!staged || (data && typeof data === 'object' && 'turnId' in data && data.turnId !== request.turnId)) throw new ApiError(502, 'CHAT_INVALID_RESPONSE')
          completed = true
          const result = staged
          setTurns(items => items.map(turn => turn.request.turnId === request.turnId ? { ...turn, result } : turn))
          pending.current = undefined
        }
      }, () => {})
      if (!completed) throw new ApiError(502, 'CHAT_INVALID_RESPONSE')
    } catch (cause) {
      if (version === generation.current && !completed) {
        retryMode.current = terminalError || (cause instanceof ApiError && cause.code === 'CHAT_CANCELLED') ? 'new' : 'recover'
        setError(getErrorMessage(active.signal.aborted ? new ApiError(0, 'CHAT_CANCELLED') : cause))
      }
    } finally {
      clearTimeout(timeout)
      if (version === generation.current) { controller.current = undefined; setBusy(false); setStatus('') }
    }
  }
  const send = (message: string, actionId?: string) => {
    const text = message.trim()
    if (!text || text.length > 2000 || controller.current) return
    const credentials = currentSession.current ??= session(identity)
    const request = { sessionId: credentials.sessionId, turnId: crypto.randomUUID(), message: text, ...(actionId ? { actionId } : {}) }
    setTurns(items => [...items.slice(-19), { request }]); void run(request)
  }
  const retry = () => {
    if (!pending.current || controller.current) return
    const previous = pending.current
    const request = retryMode.current === 'new' ? { ...previous, turnId: crypto.randomUUID() } : previous
    if (request !== previous) setTurns(items => items.map(turn => turn.request.turnId === previous.turnId ? { request } : turn))
    void run(request)
  }
  return { turns, busy, status, error, send, stop, reset, canRetry: Boolean(error && pending.current),
    retryLabel: retryMode.current === 'new' ? 'Thử lại' : 'Khôi phục kết quả', retry }
}
