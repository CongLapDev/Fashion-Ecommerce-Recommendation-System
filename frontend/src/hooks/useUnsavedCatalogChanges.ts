import { useContext, useEffect } from 'react'
import { UNSAFE_NavigationContext } from 'react-router-dom'

const warning = 'Bạn có thay đổi chưa lưu. Rời trang và bỏ các thay đổi này?'
/** BrowserRouter does not support useBlocker: guard its navigator plus browser unload/back. */
export function useUnsavedCatalogChanges(dirty: boolean) {
  const { navigator } = useContext(UNSAFE_NavigationContext)
  useEffect(() => {
    if (!dirty) return
    const push = navigator.push, replace = navigator.replace
    navigator.push = (...args) => { if (confirm(warning)) push.apply(navigator, args) }
    navigator.replace = (...args) => { if (confirm(warning)) replace.apply(navigator, args) }
    const unload = (event: BeforeUnloadEvent) => { event.preventDefault(); event.returnValue = '' }
    let index = window.history.state?.idx ?? 0, restoring = false
    // Capture before BrowserRouter notifies subscribers on a denied back/forward navigation.
    const guardedPop = (event: PopStateEvent) => {
      const next = window.history.state?.idx ?? 0
      if (restoring) { event.stopImmediatePropagation(); restoring = false; index = next; return }
      if (next !== index) {
        if (!confirm(warning)) { event.stopImmediatePropagation(); restoring = true; window.history.go(index - next); return }
        index = next; return
      }
    }
    window.addEventListener('beforeunload', unload)
    window.addEventListener('popstate', guardedPop, true)
    return () => { navigator.push = push; navigator.replace = replace; window.removeEventListener('beforeunload', unload); window.removeEventListener('popstate', guardedPop, true) }
  }, [dirty, navigator])
}
