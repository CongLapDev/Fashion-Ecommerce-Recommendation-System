import { useEffect, useRef, useState, type FormEvent, type KeyboardEvent } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/auth-context'
import { useChatbot } from '../hooks/useChatbot'
import './ChatWidget.css'

function ContactIcon({ channel }: { channel: 'phone' | 'zalo' | 'telegram' | 'support' }) {
  if (channel === 'zalo') return <svg className="chat-channel-icon" viewBox="0 0 32 32" aria-hidden="true"><rect width="32" height="32" rx="8" fill="#0068ff" /><path d="M25 15c0 6-6 10-12 8l-5 2 1-5C4 13 9 6 16 6c5 0 9 4 9 9Z" fill="white" /><path d="M12 12h8l-8 7h8" fill="none" stroke="#0068ff" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" /></svg>
  if (channel === 'telegram') return <svg className="chat-channel-icon" viewBox="0 0 32 32" aria-hidden="true"><circle cx="16" cy="16" r="16" fill="#229ed9" /><path d="m7 15 18-7-3 17-6-5-4 3 1-7 9-6-11 8Z" fill="white" stroke="white" strokeWidth=".7" strokeLinejoin="round" /></svg>
  return <svg className="chat-channel-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{channel === 'phone'
    ? <path d="m7 3 3 5-3 3c1.4 2.7 3.3 4.6 6 6l3-3 5 3-1 4C10 23 1 14 3 4Z" />
    : <><path d="M4 13v-2a8 8 0 0 1 16 0v2M4 12H2v6h4v-6ZM20 12h2v6h-4v-6ZM20 18c0 3-3 3-6 3" /><path d="M11 20h4v2h-4Z" /></>}</svg>
}

function CloseIcon() {
  return <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.3" strokeLinecap="round" aria-hidden="true"><path d="m6 6 12 12M18 6 6 18" /></svg>
}

export function ChatWidget() {
  const { userId, ready } = useAuth()
  return ready ? <ChatPanel key={userId ?? 'guest'} identity={userId ?? 'guest'} /> : null
}

function ChatPanel({ identity }: { identity: string }) {
  const chat = useChatbot(identity)
  const [open, setOpen] = useState(false)
  const [message, setMessage] = useState('')
  const [optionsOpen, setOptionsOpen] = useState(false)
  const [contactOpen, setContactOpen] = useState(false)
  const options = useRef<HTMLDivElement>(null)
  const optionsButton = useRef<HTMLButtonElement>(null)
  const contactButton = useRef<HTMLButtonElement>(null)
  const contact = useRef<HTMLElement>(null)
  const trigger = useRef<HTMLButtonElement>(null)
  const input = useRef<HTMLTextAreaElement>(null)
  const panel = useRef<HTMLElement>(null)
  const messages = useRef<HTMLDivElement>(null)
  useEffect(() => { if (open) input.current?.focus() }, [open])
  useEffect(() => { if (contactOpen) contact.current?.querySelector<HTMLAnchorElement>('a')?.focus() }, [contactOpen])
  useEffect(() => {
    if (!optionsOpen) return
    options.current?.querySelector<HTMLButtonElement>('.chat-options button')?.focus()
    const dismiss = (event: PointerEvent) => {
      if (!options.current?.contains(event.target as Node)) setOptionsOpen(false)
    }
    document.addEventListener('pointerdown', dismiss)
    return () => document.removeEventListener('pointerdown', dismiss)
  }, [optionsOpen])
  useEffect(() => {
    if (!open) return
    const overflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    const escape = (event: globalThis.KeyboardEvent) => {
      if (event.key === 'Escape' && !event.defaultPrevented) { setOpen(false); setOptionsOpen(false); setContactOpen(false); trigger.current?.focus() }
    }
    document.addEventListener('keydown', escape)
    return () => { document.body.style.overflow = overflow; document.removeEventListener('keydown', escape) }
  }, [open])
  useEffect(() => {
    if (messages.current) messages.current.scrollTop = messages.current.scrollHeight
  }, [chat.turns, chat.status, chat.error, open])
  function close() { setOpen(false); setOptionsOpen(false); setContactOpen(false); trigger.current?.focus() }
  function keyboard(event: KeyboardEvent<HTMLElement>) {
    if (event.key === 'Escape') {
      event.preventDefault()
      if (optionsOpen) { setOptionsOpen(false); optionsButton.current?.focus() }
      else if (contactOpen) { setContactOpen(false); contactButton.current?.focus() }
      else close()
    }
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
    if (actionId === 'CONTACT_ADMIN') { setOptionsOpen(false); setContactOpen(true); return }
    chat.send(text, actionId); input.current?.focus()
  }
  return <>
    <button ref={trigger} className="chat-launcher" aria-label="Mở tư vấn" aria-expanded={open} aria-controls="hcl-chat" onClick={() => setOpen(value => !value)}>
      <svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" aria-hidden="true"><path d="M21 11.5a8.5 8.5 0 0 1-8.5 8.5H4l-2 2V11.5a9.5 9.5 0 0 1 19 0Z" /><path d="M7 11h10M7 15h6" /></svg>
      <span>Tư vấn</span>
    </button>
    {open && <div className="chat-backdrop" onClick={close}>
      <section id="hcl-chat" className="chat-panel" role="dialog" aria-modal="true" aria-labelledby="chat-title" ref={panel} onKeyDown={keyboard} onClick={event => event.stopPropagation()}>
        <header className="chat-header">
          <div className="chat-heading"><span className="chat-avatar" aria-hidden="true"><svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5"><path d="M20 11a8 8 0 0 1-8 8H4l-2 2V11a9 9 0 0 1 18 0Z" /><path d="M7 10h8M7 14h5" /></svg></span><div><h2 id="chat-title">Tư vấn</h2><p>Giúp bạn chọn sản phẩm phù hợp</p></div></div>
          <div className="chat-header-actions">
            <div className="chat-options-wrap" ref={options}>
              <button ref={optionsButton} type="button" className="chat-icon-button" aria-label="Tùy chọn tư vấn" aria-expanded={optionsOpen} aria-controls="chat-options" onClick={() => setOptionsOpen(value => !value)}><svg width="21" height="21" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><circle cx="5" cy="12" r="2" /><circle cx="12" cy="12" r="2" /><circle cx="19" cy="12" r="2" /></svg></button>
              {optionsOpen && <div id="chat-options" className="chat-options" role="group" aria-label="Tùy chọn hội thoại">
                <button type="button" onClick={() => { chat.reset(); setMessage(''); setOptionsOpen(false); setContactOpen(false); input.current?.focus() }}>Cuộc trò chuyện mới</button>
                <button type="button" onClick={() => { setOptionsOpen(false); setContactOpen(true); contactButton.current?.focus() }}>Liên hệ quản trị viên</button>
              </div>}
            </div>
            <button type="button" className="chat-icon-button" onClick={close} aria-label="Đóng tư vấn"><CloseIcon /></button>
          </div>
        </header>
        <div className="chat-messages" ref={messages} role="log" aria-label="Nội dung tư vấn" aria-live="polite" aria-relevant="additions text">
          {!chat.turns.length && <div className="chat-welcome"><span className="chat-eyebrow">Cùng chọn đồ nhé</span><p>Bạn đang tìm trang phục nào?</p><p>Kể mình nghe dịp mặc, kiểu đồ hoặc ngân sách bạn muốn.</p><div className="chat-starters"><button onClick={() => sendAction('Tôi muốn tìm áo đi làm')}>Tìm áo đi làm <span aria-hidden="true">↗</span></button><button onClick={() => sendAction('Cửa hàng có những loại đồ nào?')}>Shop có gì? <span aria-hidden="true">↗</span></button><button onClick={() => sendAction('Hướng dẫn chọn size', 'SIZE_GUIDE')}>Hướng dẫn chọn size <span aria-hidden="true">↗</span></button></div></div>}
          {chat.turns.map((turn, index) => <div className="chat-turn" key={turn.request.turnId}>
            <p className="chat-user"><span className="sr-only">Bạn: </span>{turn.request.message}</p>
            {turn.result && <div className="chat-answer"><p>{turn.result.reply}</p>
              {turn.result.products.map(product => <Link className="chat-product" key={product.variantId} to={`/products/${encodeURIComponent(product.slug)}`} onClick={close}>
                {product.imageUrl && <img src={product.imageUrl} alt="" loading="lazy" referrerPolicy="no-referrer" />}
                <div><strong title={product.name}>{product.name}</strong><span>{[product.size ? `Size ${product.size}` : product.availableSizes?.length ? `Còn size: ${product.availableSizes.join(', ')}` : null, product.color].filter(Boolean).join(' · ')}</span><b>{new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(product.price)}</b><span className="chat-product-detail">Xem chi tiết <span aria-hidden="true">↗</span></span></div>
              </Link>)}
              {index === chat.turns.length - 1 && <div className="chat-actions">{turn.result.suggestedActions.map(action => <button key={action.id} disabled={chat.busy} onClick={() => sendAction(action.label, action.id)}>{action.label}</button>)}</div>}
            </div>}
          </div>)}
          {chat.busy && <div className="chat-status" role="status"><span className="chat-typing" aria-hidden="true"><i /><i /><i /></span><span>{chat.status || 'Mình đang xử lý yêu cầu…'}</span></div>}
          {chat.error && <div className="chat-error" role="alert"><p>{chat.error}</p>{chat.canRetry && <button onClick={chat.retry}>{chat.retryLabel}</button>}</div>}
        </div>
        {contactOpen && <section id="chat-contact" className="chat-contact" aria-labelledby="chat-contact-title" ref={contact}>
          <div className="chat-contact-heading"><h3 id="chat-contact-title">Liên hệ quản trị viên</h3><button type="button" className="chat-icon-button" aria-label="Ẩn thông tin liên hệ" onClick={() => { setContactOpen(false); contactButton.current?.focus() }}><CloseIcon /></button></div>
          <p>Chọn kênh để liên hệ trực tiếp với cửa hàng.</p>
          <span className="chat-contact-number">0967317150</span>
          <div className="chat-contact-links"><a href="tel:0967317150"><ContactIcon channel="phone" /><span>Gọi điện</span></a><a href="https://zalo.me/0967317150" target="_blank" rel="noopener noreferrer"><ContactIcon channel="zalo" /><span>Zalo</span><span className="sr-only"> (mở tab mới)</span></a><a href="https://t.me/Lapdzvll" target="_blank" rel="noopener noreferrer"><ContactIcon channel="telegram" /><span>Telegram</span><span className="sr-only"> (mở tab mới)</span></a></div>
        </section>}
        <form className="chat-compose" onSubmit={submit}>
          <label className="sr-only" htmlFor="chat-message">Tin nhắn tư vấn</label>
          <textarea id="chat-message" ref={input} value={message} maxLength={2000} rows={2} placeholder="Bạn đang muốn tìm gì?…" onChange={event => setMessage(event.target.value)} onKeyDown={event => {
            if (event.key === 'Enter' && !event.shiftKey && !event.nativeEvent.isComposing) { event.preventDefault(); event.currentTarget.form?.requestSubmit() }
          }} />
          <div className="chat-compose-actions"><small>{message.length ? `${message.length}/2000` : 'Nhấn Enter để gửi'}</small>{chat.busy ? <button type="button" className="chat-send" onClick={chat.stop}>Dừng</button> : <button type="submit" className="chat-send" disabled={!message.trim()}>Gửi <span aria-hidden="true">↑</span></button>}</div>
          <button ref={contactButton} type="button" className="chat-contact-trigger" aria-expanded={contactOpen} aria-controls="chat-contact" onClick={() => { setOptionsOpen(false); setContactOpen(value => !value) }}><ContactIcon channel="support" />Liên hệ quản trị viên <span aria-hidden="true">↗</span></button>
        </form>
      </section>
    </div>}
  </>
}
