export const RETURN_UPDATED = 'hcl:return-updated'

export function notifyReturnUpdated() {
  window.dispatchEvent(new Event(RETURN_UPDATED))
}
