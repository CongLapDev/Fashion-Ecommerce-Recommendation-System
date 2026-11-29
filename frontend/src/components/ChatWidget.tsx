import { useEffect, useRef, useState, type FormEvent, type KeyboardEvent } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/auth-context'
import { useChatbot } from '../hooks/useChatbot'
import './ChatWidget.css'

export function ChatWidget() {
  const { userId, ready } = useAuth()
  return ready ? <ChatPanel key={userId ?? 'guest'} identity={userId ?? 'guest'} /> : null
}

function ChatPanel({ identity }: { identity: string }) {
  const chat = useChatbot(identity)
  const [open, setOpen] = useState(false)
  const [message, setMessage] = useState('')
  const trigger = useRef<HTMLButtonElement>(null)
  const input = useRef<HTMLTextAreaElement>(null)
  const panel = useRef<HTMLElement>(null)
  const messages = useRef<HTMLDivElement>(null)
  useEffect(() => { if (open) input.current?.focus() }, [open])
  useEffect(() => {
    if (!open) return
    const overflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    const escape = (event: globalThis.KeyboardEvent) => {
      if (event.key === 'Escape' && !event.defaultPrevented) { setOpen(false); trigger.current?.focus() }
    }
    document.addEventListener('keydown', escape)
    return () => { document.body.style.overflow = overflow; document.removeEventListener('keydown', escape) }
  }, [open])
  useEffect(() => {
    if (messages.current) messages.current.scrollTop = messages.current.scrollHeight
  }, [chat.turns, chat.status, chat.error, open])
  function close() { setOpen(false); trigger.current?.focus() }
  function keyboard(event: KeyboardEvent<HTMLElement>) {
    if (event.key === 'Escape') { event.preventDefault(); close() }
    if (event.key !== 'Tab') return
    const elements = Array.from(panel.current?.querySelectorAll<HTMLElement>('button:not(:disabled), a[href], textarea:not(:disabled)') ?? [])
    const first = elements[0], last = elements[elements.length - 1]
    if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last?.focus() }
    else if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first?.focus() }
  }
  function submit(event: FormEvent) {
    event.preventDefault()
    if (!message.trim() || chat.busy) return
    chat.send(message); setMessage(''); input.current?.focus()
  }
  function sendAction(text: string, actionId?: string) {
    chat.send(text, actionId); input.current?.focus()
  }
  return <>
    <button ref={trigger} className="chat-launcher" aria-label="Mở tư vấn HCL" aria-expanded={open} aria-controls="hcl-chat" onClick={() => setOpen(value => !value)}>
      <svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" aria-hidden="true"><path d="M21 11.5a8.5 8.5 0 0 1-8.5 8.5H4l-2 2V11.5a9.5 9.5 0 0 1 19 0Z" /><path d="M7 11h10M7 15h6" /></svg>
      <span>Tư vấn HCL</span>
    </button>
    {open && <div className="chat-backdrop" onClick={close}>
      <section id="hcl-chat" className="chat-panel" role="dialog" aria-modal="true" aria-labelledby="chat-title" ref={panel} onKeyDown={keyboard} onClick={event => event.stopPropagation()}>
        <header className="chat-header"><div><h2 id="chat-title">Tư vấn HCL</h2><p>Tìm trang phục phù hợp trong cửa hàng</p></div><button type="button" onClick={close} aria-label="Đóng tư vấn">×</button></header>
        <div className="chat-toolbar"><span>Hội thoại tạm thời</span><button type="button" onClick={() => { chat.reset(); setMessage(''); input.current?.focus() }}>Bắt đầu lại</button></div>
        <div className="chat-messages" ref={messages} role="log" aria-label="Nội dung tư vấn" aria-live="polite" aria-relevant="additions text">
          {!chat.turns.length && <div className="chat-welcome"><p>Bạn đang tìm trang phục nào?</p><p>Bạn có thể kể dịp mặc hoặc kiểu đồ mình đang cần.</p><button onClick={() => sendAction('Tôi muốn tìm áo đi làm')}>Tìm áo đi làm</button><button onClick={() => sendAction('Cửa hàng có những loại đồ nào?')}>Shop có gì?</button><button onClick={() => sendAction('Hướng dẫn chọn size')}>Hướng dẫn chọn size</button></div>}
          {chat.turns.map((turn, index) => <div className="chat-turn" key={turn.request.turnId}>
            <p className="chat-user"><span className="sr-only">Bạn: </span>{turn.request.message}</p>
            {turn.result && <div className="chat-answer"><p>{turn.result.reply}</p>
              {turn.result.products.map(product => <Link className="chat-product" key={product.variantId} to={`/products/${encodeURIComponent(product.slug)}`} onClick={close}>
                {product.imageUrl && <img src={product.imageUrl} alt="" loading="lazy" referrerPolicy="no-referrer" />}
                <div><strong>{product.name}</strong><span>{[product.size ? `Size ${product.size}` : product.availableSizes?.length ? `Còn size: ${product.availableSizes.join(', ')}` : null, product.color].filter(Boolean).join(' · ')}</span><b>{new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(product.price)}</b></div>
              </Link>)}
              {index === chat.turns.length - 1 && <div className="chat-actions">{turn.result.suggestedActions.map(action => <button key={action.id} disabled={chat.busy} onClick={() => sendAction(action.label, action.id)}>{action.label}</button>)}</div>}
            </div>}
          </div>)}
          {chat.busy && <p className="chat-status" role="status">{chat.status || 'Đang tư vấn…'}</p>}
          {chat.error && <div className="chat-error" role="alert"><p>{chat.error}</p>{chat.canRetry && <button onClick={chat.retry}>{chat.retryLabel}</button>}</div>}
        </div>
        <form className="chat-compose" onSubmit={submit}>
          <label className="sr-only" htmlFor="chat-message">Tin nhắn tư vấn</label>
          <textarea id="chat-message" ref={input} value={message} maxLength={2000} rows={2} placeholder="Ví dụ: áo trắng size L dưới 500 nghìn…" onChange={event => setMessage(event.target.value)} onKeyDown={event => {
            if (event.key === 'Enter' && !event.shiftKey && !event.nativeEvent.isComposing) { event.preventDefault(); event.currentTarget.form?.requestSubmit() }
          }} />
          <div><small>{message.length}/2000</small>{chat.busy ? <button type="button" onClick={chat.stop}>Dừng</button> : <button type="submit" disabled={!message.trim()}>Gửi</button>}</div>
        </form>
      </section>
    </div>}
  </>
}
