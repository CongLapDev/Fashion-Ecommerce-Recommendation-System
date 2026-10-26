import { afterEach, describe, expect, it, vi } from 'vitest'
import { apiStream, tokens } from '../api/client'
import { createSseParser, readSse } from '../utils/sse'

afterEach(() => { tokens.clear('LOGOUT'); vi.unstubAllGlobals() })

describe('SSE protocol and JWT transport', () => {
  it('parses comments, CR/LF boundaries, multiple data lines and IDs without dispatching incomplete events', () => {
    const events = vi.fn(), parse = createSseParser(events)
    parse(':ping\r'); parse('\nevent: notification\r\nid: one\r\ndata: {"a":\r');
    parse('\ndata: 1}\r\n\r'); parse('\nunknown: ignored\ndata: next\n\ndata: unfinished')
    expect(events.mock.calls.map(([event]) => event)).toEqual([
      { event: 'notification', id: 'one', data: '{"a":\n1}' }, { event: 'message', id: 'one', data: 'next' },
    ])
  })

  it('decodes split UTF-8, cleans the reader and handles abort while waiting for data', async () => {
    const bytes = new TextEncoder().encode('event: notification\ndata: Đơn hàng mới\n\n')
    const response = new Response(new ReadableStream({ start(controller) { for (const byte of bytes) controller.enqueue(Uint8Array.of(byte)); controller.close() } }))
    const events = vi.fn()
    await readSse(response, new AbortController().signal, events, vi.fn())
    expect(events.mock.calls[0][0].data).toBe('Đơn hàng mới')
    const cancel = vi.fn(), controller = new AbortController()
    const pending = readSse(new Response(new ReadableStream({ cancel })), controller.signal, events, vi.fn())
    controller.abort(); await pending
    expect(cancel).toHaveBeenCalledTimes(1)
  })

  it('refreshes a rejected JWT once and only sends access tokens in Authorization headers', async () => {
    tokens.set({ accessToken: 'old-token', refreshToken: 'fixture', expiresIn: 900, tokenType: 'Bearer' })
    const fetch = vi.fn().mockResolvedValueOnce(new Response('', { status: 401 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ success: true, data: { accessToken: 'new-token', refreshToken: 'fixture', expiresIn: 900, tokenType: 'Bearer' } })))
      .mockResolvedValueOnce(new Response(':ping\n\n', { headers: { 'Content-Type': 'text/event-stream' } }))
    vi.stubGlobal('fetch', fetch)
    const response = await apiStream('/v1/admin/notifications/stream', new AbortController().signal)
    expect(response.ok).toBe(true)
    expect(fetch).toHaveBeenCalledTimes(3)
    expect(new Headers(fetch.mock.calls[0][1].headers).get('Authorization')).toBe('Bearer old-token')
    expect(new Headers(fetch.mock.calls[2][1].headers).get('Authorization')).toBe('Bearer new-token')
    expect(fetch.mock.calls.every(([url]) => !String(url).includes('token='))).toBe(true)
  })

  it('expires the session on a second 401, and rejects a non-stream response', async () => {
    tokens.set({ accessToken: 'rejected', refreshToken: 'fixture', expiresIn: 900, tokenType: 'Bearer' })
    vi.stubGlobal('fetch', vi.fn().mockResolvedValueOnce(new Response('', { status: 401 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ data: { accessToken: 'rejected-again', refreshToken: 'fixture', expiresIn: 900, tokenType: 'Bearer' } })))
      .mockResolvedValueOnce(new Response('', { status: 401 })))
    await expect(apiStream('/v1/admin/notifications/stream', new AbortController().signal)).rejects.toMatchObject({ status: 401 })
    expect(tokens.access()).toBeNull()
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('<html>proxy error</html>', { headers: { 'Content-Type': 'text/html' } })))
    await expect(apiStream('/v1/admin/notifications/stream', new AbortController().signal)).rejects.toMatchObject({ code: 'STREAM_INVALID_RESPONSE' })
  })
})
