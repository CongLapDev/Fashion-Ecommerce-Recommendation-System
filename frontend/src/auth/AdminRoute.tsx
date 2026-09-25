import{Navigate,Outlet}from'react-router-dom';import{hasRole}from'../api/client';
export function AdminRoute(){return hasRole('ROLE_ADMIN')?<Outlet/>:<Navigate to="/" replace/>}
