import { act, cleanup, renderHook, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { useChatbot } from '../hooks/useChatbot'
import { streamChat } from '../api/chatbot'
import { apiPostStream, tokens } from '../api/client'

vi.mock('../api/chatbot', async importOriginal => ({ ...await importOriginal<typeof import('../api/chatbot')>(), streamChat: vi.fn() }))
const encode = (event: string, data: unknown) => new TextEncoder().encode(`event: ${event}\ndata: ${JSON.stringify(data)}\n\n`)
let channel: ReadableStreamDefaultController<Uint8Array>
beforeEach(() => {
  vi.clearAllMocks(); sessionStorage.clear()
  vi.mocked(streamChat).mockImplementation(async () => new Response(new ReadableStream({ start(controller) { channel = controller } }), { headers: { 'Content-Type': 'text/event-stream' } }))
})
afterEach(() => { cleanup(); vi.unstubAllGlobals(); tokens.clear('LOGOUT') })

it('starts a fresh server session when the visible transcript is recreated after a remount', async () => {
  sessionStorage.setItem('hcl-chat:guest', JSON.stringify({ sessionId: 'hidden-old-session', token: 'hidden-old-token' }))
  const first = renderHook(() => useChatbot('guest'))
  act(() => first.result.current.send('Tìm áo đi làm'))
  await waitFor(() => expect(streamChat).toHaveBeenCalledTimes(1))
  const original = vi.mocked(streamChat).mock.calls[0]
  expect(original[0].sessionId).not.toBe('hidden-old-session')
  first.unmount()
  const second = renderHook(() => useChatbot('guest'))
  expect(second.result.current.turns).toEqual([])
  act(() => second.result.current.send('Tìm quần cho nữ'))
  await waitFor(() => expect(streamChat).toHaveBeenCalledTimes(2))
  const next = vi.mocked(streamChat).mock.calls[1]
  expect(next[0].sessionId).not.toBe(original[0].sessionId)
  expect(next[1]).not.toBe(original[1])
  expect(original[2].aborted).toBe(true)
})

it('shows a result only after done, while status can update immediately', async () => {
  const { result } = renderHook(() => useChatbot('guest'))
  act(() => result.current.send('Áo trắng size L'))
  await waitFor(() => expect(streamChat).toHaveBeenCalledTimes(1))
  const request = vi.mocked(streamChat).mock.calls[0][0]
  await act(async () => {
    channel.enqueue(encode('status', { message: 'Đang kiểm tra kho…' }))
    channel.enqueue(encode('result', { sessionId: request.sessionId, turnId: request.turnId, reply: 'Có sản phẩm phù hợp.', products: [], suggestedActions: [] }))
  })
  expect(result.current.status).toBe('Đang kiểm tra kho…')
  expect(result.current.turns[0].result).toBeUndefined()
  await act(async () => { channel.enqueue(encode('done', {})); channel.close() })
  expect(result.current.turns[0].result?.reply).toBe('Có sản phẩm phù hợp.')
  expect(result.current.busy).toBe(false)
})

it('discards an incomplete result and retries explicitly using the same turn ID', async () => {
  const { result } = renderHook(() => useChatbot('guest'))
  act(() => result.current.send('Tìm áo'))
  await waitFor(() => expect(streamChat).toHaveBeenCalledTimes(1))
  const request = vi.mocked(streamChat).mock.calls[0][0]
  await act(async () => {
    channel.enqueue(encode('result', { ...request, reply: 'Không được hiện', products: [], suggestedActions: [] })); channel.close()
  })
  expect(result.current.turns[0].result).toBeUndefined()
  expect(result.current.canRetry).toBe(true)
  expect(result.current.retryLabel).toBe('Khôi phục kết quả')
  expect(streamChat).toHaveBeenCalledTimes(1)
  act(() => result.current.retry())
  await waitFor(() => expect(streamChat).toHaveBeenCalledTimes(2))
  expect(vi.mocked(streamChat).mock.calls[1][0]).toEqual(request)
  expect(result.current.turns).toHaveLength(1)
})

it.each(['CHAT_UNAVAILABLE', 'CHAT_CANCELLED', 'CHAT_PROVIDER_RATE_LIMIT', 'CHAT_TIMEOUT'])('retries a terminal %s error as an explicit new turn', async code => {
  const { result } = renderHook(() => useChatbot('guest'))
  act(() => result.current.send('Tìm áo'))
  await waitFor(() => expect(streamChat).toHaveBeenCalledTimes(1))
  const original = vi.mocked(streamChat).mock.calls[0][0]
  await act(async () => { channel.enqueue(encode('error', { code, message: 'Không thể xử lý' })) })
  expect(result.current.retryLabel).toBe('Thử lại')
  expect(streamChat).toHaveBeenCalledTimes(1)
  act(() => result.current.retry())
  await waitFor(() => expect(streamChat).toHaveBeenCalledTimes(2))
  const next = vi.mocked(streamChat).mock.calls[1][0]
  expect(next.turnId).not.toBe(original.turnId)
  expect(next.sessionId).toBe(original.sessionId)
  expect(next.message).toBe(original.message)
  expect(result.current.turns).toHaveLength(1)
})

it('keeps the same turn ID when a busy response may indicate the original request is running', async () => {
  const { result } = renderHook(() => useChatbot('guest'))
  act(() => result.current.send('Tìm áo'))
  await waitFor(() => expect(streamChat).toHaveBeenCalledTimes(1))
  const request = vi.mocked(streamChat).mock.calls[0][0]
  await act(async () => { channel.enqueue(encode('error', { code: 'CHAT_BUSY' })) })
  act(() => result.current.retry())
  await waitFor(() => expect(streamChat).toHaveBeenCalledTimes(2))
  expect(vi.mocked(streamChat).mock.calls[1][0]).toEqual(request)
})

it('ignores unknown non-JSON events and rejects a done event for another turn', async () => {
  const { result } = renderHook(() => useChatbot('guest'))
  act(() => result.current.send('Tìm áo'))
  await waitFor(() => expect(streamChat).toHaveBeenCalledTimes(1))
  const request = vi.mocked(streamChat).mock.calls[0][0]
  await act(async () => {
    channel.enqueue(new TextEncoder().encode('event: extension\ndata: plain-text\n\n'))
    channel.enqueue(encode('status', { message: 'Đang kiểm tra' }))
  })
  expect(result.current.status).toBe('Đang kiểm tra')
  await act(async () => {
    channel.enqueue(encode('result', { ...request, reply: 'Không được hiện', products: [], suggestedActions: [] }))
    channel.enqueue(encode('done', { turnId: 'another-turn' }))
  })
  expect(result.current.turns[0].result).toBeUndefined()
  expect(result.current.canRetry).toBe(true)
})

it('aborts in-flight work and clears conversation when identity changes', async () => {
  const { result, rerender } = renderHook(({ identity }) => useChatbot(identity), { initialProps: { identity: 'first-user' } })
  act(() => result.current.send('Áo màu xanh'))
  await waitFor(() => expect(streamChat).toHaveBeenCalledTimes(1))
  const signal = vi.mocked(streamChat).mock.calls[0][2]
  rerender({ identity: 'second-user' })
  expect(signal.aborted).toBe(true)
  expect(result.current.turns).toEqual([])
  expect(result.current.busy).toBe(false)
})

it('POST stream preserves JWT, guest token and backend error codes without reconnect', async () => {
  tokens.set({ accessToken: 'test-token', refreshToken: 'test-refresh', tokenType: 'Bearer', expiresIn: 900 }, true)
  const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify({ success: false, errorCode: 'CHAT_RATE_LIMIT' }), { status: 429 }))
  vi.stubGlobal('fetch', fetchMock)
  await expect(apiPostStream('/v1/chat/stream', { message: 'Áo' }, new AbortController().signal, { 'X-Chat-Token': 'guest-token' })).rejects.toMatchObject({ code: 'CHAT_RATE_LIMIT' })
  expect(fetchMock).toHaveBeenCalledTimes(1)
  const init = fetchMock.mock.calls[0][1] as RequestInit
  expect(init.method).toBe('POST')
  expect(new Headers(init.headers).get('Authorization')).toBe('Bearer test-token')
  expect(new Headers(init.headers).get('X-Chat-Token')).toBe('guest-token')
})
