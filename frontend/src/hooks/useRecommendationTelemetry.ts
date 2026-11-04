import { useCallback, useEffect, useRef } from 'react'
import { useAuth } from '../auth/auth-context'
import type { TelemetryPresentation } from '../api/recommendation'
import { sendTelemetry, type TelemetryEvent } from '../api/recommendationTelemetry'

type Card = { element: HTMLElement; ratio: number; timer?: ReturnType<typeof setTimeout>; ready: () => void }
type Runtime = { cards: Map<string, Card>; impressions: Set<string>; clicks: Set<string>; queue: TelemetryEvent[]; flushTimer?: ReturnType<typeof setTimeout>; observer?: IntersectionObserver; active: boolean }
function runtime(): Runtime { return { cards: new Map(), impressions: new Set(), clicks: new Set(), queue: [], active: false } }
function uncovered(element: HTMLElement) {
  const dialogs = [...document.querySelectorAll<HTMLElement>('dialog[open], [role="dialog"][aria-modal="true"]')]
    .filter(dialog => !dialog.hidden && dialog.getAttribute('aria-hidden') !== 'true' && getComputedStyle(dialog).display !== 'none' && getComputedStyle(dialog).visibility !== 'hidden')
  const top = dialogs[dialogs.length - 1]
  return !top || top.contains(element)
}
export function useRecommendationTelemetry(response: TelemetryPresentation | null) {
  const { userId, roles, ready } = useAuth()
  const enabled = ready && userId !== null && roles.includes('ROLE_CUSTOMER') && !roles.includes('ROLE_ADMIN')
  const key = `${enabled ? userId : ''}:${response?.renderId ?? ''}`
  const state = useRef<{ key: string; value: Runtime }>({ key, value: runtime() })
  if (state.current.key !== key) state.current = { key, value: runtime() }
  const value = state.current.value
  const metadata = useRef(response); metadata.current = response
  const flush = useCallback(() => {
    if (value.flushTimer) clearTimeout(value.flushTimer)
    value.flushTimer = undefined
    const events = value.queue.splice(0, 40)
    if (userId && events.length) void sendTelemetry(userId, events)
  }, [value, userId])
  const emit = useCallback((id: string, type: 'IMPRESSION' | 'CLICK') => {
    const data = metadata.current, item = data?.recommendations.find(item => item.productId === id)
    if (!enabled || !data?.renderId || !item?.telemetryToken || !value.active) return
    const seen = type === 'CLICK' ? value.clicks : value.impressions
    if (seen.has(id)) return
    const implicit = type === 'CLICK' && !value.impressions.has(id)
    seen.add(id)
    if (implicit) value.impressions.add(id)
    value.queue.push({ renderId: data.renderId, productId: id, token: item.telemetryToken, eventType: type, implicit })
    if (value.queue.length >= 40) flush()
    else if (!value.flushTimer) value.flushTimer = setTimeout(flush, 250)
  }, [enabled, value, flush])
  const evaluate = useCallback((id: string) => {
    const card = value.cards.get(id)
    if (!card) return
    const image = card.element.querySelector<HTMLImageElement>('img.product-img--primary')
    const visible = card.element.querySelector('article') ?? card.element
    const style = getComputedStyle(visible)
    const loaded = image !== null && image.complete && image.naturalWidth > 0
    const shown = style.display !== 'none' && style.visibility !== 'hidden' && (style.opacity === '' || Number(style.opacity) >= 0.99)
    if (!value.active || document.hidden || card.ratio < 0.5 || !loaded || !shown || !uncovered(card.element)) {
      if (card.timer) clearTimeout(card.timer)
      card.timer = undefined; return
    }
    if (!card.timer && !value.impressions.has(id)) card.timer = setTimeout(() => {
      card.timer = undefined
      if (!document.hidden && card.ratio >= 0.5 && uncovered(card.element)) emit(id, 'IMPRESSION')
    }, 1000)
  }, [value, emit])
  const observe = useCallback((id: string, element: HTMLElement | null) => {
    const old = value.cards.get(id)
    if (old) { if (old.timer) clearTimeout(old.timer); value.observer?.unobserve(old.element); old.element.removeEventListener('load', old.ready, true); old.element.removeEventListener('transitionend', old.ready); value.cards.delete(id) }
    if (!element) return
    const ready = () => evaluate(id)
    value.cards.set(id, { element, ratio: 0, ready })
    element.addEventListener('load', ready, true); element.addEventListener('transitionend', ready)
    value.observer?.observe(element)
  }, [value, evaluate])
  useEffect(() => {
    if (!enabled || !response?.renderId) return
    value.active = true
    if (typeof IntersectionObserver !== 'undefined') {
      value.observer = new IntersectionObserver(entries => {
        for (const entry of entries) for (const [id, card] of value.cards) if (card.element === entry.target) { card.ratio = entry.isIntersecting ? entry.intersectionRatio : 0; evaluate(id) }
      }, { threshold: [0, 0.5, 1] })
      for (const card of value.cards.values()) value.observer.observe(card.element)
    }
    const visibility = () => { for (const id of value.cards.keys()) evaluate(id); if (document.hidden) flush() }
    const modals = new MutationObserver(() => { for (const id of value.cards.keys()) evaluate(id) })
    modals.observe(document.body, { childList: true, subtree: true, attributes: true, attributeFilter: ['open', 'aria-modal', 'aria-hidden', 'hidden', 'class', 'style'] })
    document.addEventListener('visibilitychange', visibility); window.addEventListener('pagehide', flush)
    return () => {
      value.active = false; value.observer?.disconnect(); value.observer = undefined
      modals.disconnect()
      for (const card of value.cards.values()) { if (card.timer) clearTimeout(card.timer); card.timer = undefined }
      flush(); document.removeEventListener('visibilitychange', visibility); window.removeEventListener('pagehide', flush)
    }
  }, [enabled, response?.renderId, value, evaluate, flush])
  const click = useCallback((id: string) => emit(id, 'CLICK'), [emit])
  return { observe, click }
}
