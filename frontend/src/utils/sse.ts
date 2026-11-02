export type SseEvent = { event: string; data: string; id: string }

/** Handles LF/CRLF/CR, multi-line data and arbitrary UTF-8 chunk boundaries. */
export function createSseParser(onEvent: (event: SseEvent) => void) {
  let line = '', data: string[] = [], event = '', id = '', previousCR = false, size = 0
  function finishLine() {
    if (!line) {
      if (data.length) onEvent({ event: event || 'message', data: data.join('\n'), id })
      data = []; event = ''; size = 0
    } else if (!line.startsWith(':')) {
      const colon = line.indexOf(':')
      const field = colon < 0 ? line : line.slice(0, colon)
      let value = colon < 0 ? '' : line.slice(colon + 1)
      if (value.startsWith(' ')) value = value.slice(1)
      if (field === 'data') data.push(value)
      else if (field === 'event') event = value
      else if (field === 'id' && !value.includes('\0')) id = value
    }
    line = ''
  }
  return (text: string) => {
    for (const char of text) {
      if (char === '\n' && previousCR) { previousCR = false; continue }
      previousCR = char === '\r'
      if (char === '\r' || char === '\n') finishLine()
      else line += char
      if (++size > 1_048_576) throw new Error('SSE event is too large')
    }
  }
}

export async function readSse(response: Response, signal: AbortSignal, onEvent: (event: SseEvent) => void, activity: () => void) {
  const reader = response.body!.getReader()
  const decoder = new TextDecoder()
  const parse = createSseParser(onEvent)
  const cancel = () => { void reader.cancel().catch(() => {}) }
  signal.addEventListener('abort', cancel)
  try {
    while (!signal.aborted) {
      const { done, value } = await reader.read()
      if (done) break
      activity()
      parse(decoder.decode(value, { stream: true }))
    }
    // An unterminated event at EOF is discarded, as required by the SSE protocol.
  } finally {
    signal.removeEventListener('abort', cancel)
    await reader.cancel().catch(() => {})
    reader.releaseLock()
  }
}
