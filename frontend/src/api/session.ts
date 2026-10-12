const SESSION_KEY = 'behaviorSessionId'

function createSessionId(): string {
  return crypto.randomUUID()
}

export function getSessionId(): string {
  const current = localStorage.getItem(SESSION_KEY)
  if (current) return current
  const created = createSessionId()
  localStorage.setItem(SESSION_KEY, created)
  return created
}

export function rotateSessionId(): string {
  const created = createSessionId()
  localStorage.setItem(SESSION_KEY, created)
  return created
}
