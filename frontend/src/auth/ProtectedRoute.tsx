import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from './auth-context'
export function ProtectedRoute(){const auth=useAuth();const location=useLocation();if(!auth.ready)return <main className="route-loading" role="status">Đang khôi phục phiên…</main>;return auth.authenticated?<Outlet/>:<Navigate to="/login" state={{from:location}} replace/>}
