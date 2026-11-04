import { lazy } from 'react'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import { AuthProvider } from './auth/AuthContext'
import { CartProvider } from './cart/CartProvider'
import { ProtectedRoute } from './auth/ProtectedRoute'
import { AdminRoute } from './auth/AdminRoute'
import { LoginPage } from './pages/LoginPage'
import { RegisterPage } from './pages/RegisterPage'
import { ForgotPage, ResendPage, ResetPasswordPage, VerifyEmailPage } from './pages/EmailActionPages'
import { ProfilePage } from './pages/ProfilePage'
import { AddressesPage } from './pages/AddressesPage'
import { PasswordPage } from './pages/PasswordPage'
import { HomePage } from './pages/HomePage'
import { ProductsPage } from './pages/ProductsPage'
import { ProductDetailPage } from './pages/ProductDetailPage'
import { CartPage } from './pages/CartPage'
import { WishlistPage } from './pages/WishlistPage'
import { CheckoutPage } from './pages/CheckoutPage'
import { OrdersPage } from './pages/OrdersPage'
import { OrderDetailPage } from './pages/OrderDetailPage'
import { PaymentReturnPage } from './pages/PaymentReturnPage'
import { AdminLayout } from './components/AdminLayout'
import { ScrollToTop } from './components/ScrollToTop'
import './App.css'

const AdminCatalogPage = lazy(() => import('./pages/AdminCatalogPage').then(module => ({ default: module.AdminCatalogPage })))
const AdminProductCreatePage = lazy(() => import('./pages/AdminProductCreatePage').then(module => ({ default: module.AdminProductCreatePage })))
const AdminProductEditPage = lazy(() => import('./pages/AdminProductEditPage').then(module => ({ default: module.AdminProductEditPage })))
const AdminCatalogReferencesPage = lazy(() => import('./pages/AdminCatalogReferencesPage').then(module => ({ default: module.AdminCatalogReferencesPage })))
const AdminInventoryPage = lazy(() => import('./pages/AdminInventoryPage').then(module => ({ default: module.AdminInventoryPage })))
const AdminCouponsPage = lazy(() => import('./pages/AdminCouponsPage').then(module => ({ default: module.AdminCouponsPage })))
const AdminOrdersPage = lazy(() => import('./pages/AdminOrdersPage').then(module => ({ default: module.AdminOrdersPage })))
const AdminReviewsPage = lazy(() => import('./pages/AdminReviewsPage').then(module => ({ default: module.AdminReviewsPage })))
const AdminReturnsPage = lazy(() => import('./pages/AdminReturnsPage').then(module => ({ default: module.AdminReturnsPage })))
const AdminReturnDetailPage = lazy(() => import('./pages/AdminReturnDetailPage').then(module => ({ default: module.AdminReturnDetailPage })))
const AdminUsersPage = lazy(() => import('./pages/AdminUsersPage').then(module => ({ default: module.AdminUsersPage })))
const AdminUserDetailPage = lazy(() => import('./pages/AdminUserDetailPage').then(module => ({ default: module.AdminUserDetailPage })))
const AdminDashboardPage = lazy(() => import('./pages/AdminDashboardPage').then(module => ({ default: module.AdminDashboardPage })))
const AdminRecommendationsPage = lazy(() => import('./pages/AdminRecommendationsPage').then(module => ({ default: module.AdminRecommendationsPage })))

export default function App() {
  return (
    <BrowserRouter>
      <ScrollToTop />
      <AuthProvider>
        <CartProvider>
        <Routes>
          {/* ── Public routes ─────────────────────────────────── */}
          <Route path="/" element={<HomePage />} />
          <Route path="/products" element={<ProductsPage />} />
          <Route path="/products/:slug" element={<ProductDetailPage />} />
          <Route path="/cart" element={<CartPage />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/verify-email" element={<VerifyEmailPage />} />
          <Route path="/resend-verification" element={<ResendPage />} />
          <Route path="/forgot-password" element={<ForgotPage />} />
          <Route path="/reset-password" element={<ResetPasswordPage />} />
          <Route path="/payment/return" element={<PaymentReturnPage />} />

          {/* ── Protected: Customer + Admin ────────────────────── */}
          <Route element={<ProtectedRoute />}>
            <Route path="/account/profile" element={<ProfilePage />} />
            <Route path="/account/addresses" element={<AddressesPage />} />
            <Route path="/account/password" element={<PasswordPage />} />
            <Route path="/wishlist" element={<WishlistPage />} />
            <Route path="/checkout" element={<CheckoutPage />} />
            <Route path="/account/orders" element={<OrdersPage />} />
            <Route path="/account/orders/:id" element={<OrderDetailPage />} />

            {/* Persistent admin shell: profile and polling survive child navigation. */}
            <Route element={<AdminRoute />}>
              <Route element={<AdminLayout />}>
                <Route path="/admin" element={<AdminDashboardPage />} />
                <Route path="/admin/recommendations" element={<AdminRecommendationsPage />} />
                <Route path="/admin/users" element={<AdminUsersPage />} />
                <Route path="/admin/users/:id" element={<AdminUserDetailPage />} />
                <Route path="/admin/returns" element={<AdminReturnsPage />} />
                <Route path="/admin/returns/:id" element={<AdminReturnDetailPage />} />
                <Route path="/admin/catalog" element={<AdminCatalogPage />} />
                <Route path="/admin/catalog/products" element={<AdminCatalogPage />} />
                <Route path="/admin/catalog/products/new" element={<AdminProductCreatePage />} />
                <Route path="/admin/catalog/products/:id/edit" element={<AdminProductEditPage />} />
                <Route path="/admin/catalog/references" element={<AdminCatalogReferencesPage />} />
                <Route path="/admin/inventory" element={<AdminInventoryPage />} />
                <Route path="/admin/coupons" element={<AdminCouponsPage />} />
                <Route path="/admin/orders" element={<AdminOrdersPage />} />
                <Route path="/admin/reviews" element={<AdminReviewsPage />} />
              </Route>
            </Route>
          </Route>

          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
        </CartProvider>
      </AuthProvider>
    </BrowserRouter>
  )
}
