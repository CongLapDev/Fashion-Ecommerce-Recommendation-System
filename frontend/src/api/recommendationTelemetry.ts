import { api, tokens, ApiError } from './client'
import { decodeUserId, decodeRoles } from '../auth/auth-context'
export type TelemetryEvent = { renderId: string; productId: string; token: string; eventType: 'IMPRESSION' | 'CLICK'; implicit: boolean }
export function canSendTelemetry(userId: string) {
  const token = tokens.access(), roles = decodeRoles(token)
  return decodeUserId(token) === userId && roles.includes('ROLE_CUSTOMER') && !roles.includes('ROLE_ADMIN')
}
export async function sendTelemetry(userId: string, events: TelemetryEvent[]) {
  if (!canSendTelemetry(userId) || !events.length) return
  const attempt = () => api('/v1/recommendations/telemetry', { method: 'POST', body: JSON.stringify({ events }), keepalive: true }, true)
  try { await attempt() } catch (error) {
    if (error instanceof ApiError && error.status < 500 && error.status !== 409) return
    await new Promise(resolve => setTimeout(resolve, 800))
    if (canSendTelemetry(userId)) await attempt().catch(() => {})
  }
}
