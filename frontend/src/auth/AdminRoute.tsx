import { Navigate, Outlet } from 'react-router-dom'
import { useAuth } from './auth-context'

export function AdminRoute() {
  const auth = useAuth()

  // Chờ auth.ready trước khi quyết định — tránh flash redirect khi đang refresh token
  if (!auth.ready) {
    return <main className="route-loading" role="status">Đang khôi phục phiên…</main>
  }

  // Phải authenticated trước, sau đó mới check role
  // (tránh decode JWT expired còn sót trong sessionStorage)
  if (!auth.authenticated) {
    return <Navigate to="/login" replace />
  }

  return auth.roles.includes('ROLE_ADMIN') ? <Outlet /> : <Navigate to="/" replace />
}
