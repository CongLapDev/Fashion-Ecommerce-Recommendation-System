import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import { AuthProvider } from './auth/AuthContext'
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
import { AdminCatalogPage } from './pages/AdminCatalogPage'
import { AdminProductCreatePage } from './pages/AdminProductCreatePage'
import { AdminProductEditPage } from './pages/AdminProductEditPage'
import { AdminCatalogReferencesPage } from './pages/AdminCatalogReferencesPage'
import { AdminInventoryPage } from './pages/AdminInventoryPage'
import { AdminCouponsPage } from './pages/AdminCouponsPage'
import { CartPage } from './pages/CartPage'
import { WishlistPage } from './pages/WishlistPage'
import { CheckoutPage } from './pages/CheckoutPage'
import { OrdersPage } from './pages/OrdersPage'
import { OrderDetailPage } from './pages/OrderDetailPage'
import { PaymentReturnPage } from './pages/PaymentReturnPage'
import { AdminOrdersPage } from './pages/AdminOrdersPage'
import { AdminReviewsPage } from './pages/AdminReviewsPage'
import { AdminReturnsPage } from './pages/AdminReturnsPage'
import { AdminReturnDetailPage } from './pages/AdminReturnDetailPage'
import { AdminLayout } from './components/AdminLayout'
import { AdminUsersPage } from './pages/AdminUsersPage'
import { AdminUserDetailPage } from './pages/AdminUserDetailPage'
import { AdminDashboardPage } from './pages/AdminDashboardPage'
import { AdminRecommendationsPage } from './pages/AdminRecommendationsPage'
import { ScrollToTop } from './components/ScrollToTop'
import './App.css'

export default function App() {
  return (
    <BrowserRouter>
      <ScrollToTop />
      <AuthProvider>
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

            {/* ── Admin only — wrapped in AdminLayout ─────────── */}
            <Route element={<AdminRoute />}>
              <Route path="/admin" element={<AdminLayout><AdminDashboardPage /></AdminLayout>} />
              <Route path="/admin/recommendations" element={<AdminLayout><AdminRecommendationsPage /></AdminLayout>} />
              <Route path="/admin/users" element={<AdminLayout><AdminUsersPage /></AdminLayout>} />
              <Route path="/admin/users/:id" element={<AdminLayout><AdminUserDetailPage /></AdminLayout>} />
              <Route path="/admin/returns" element={<AdminLayout><AdminReturnsPage /></AdminLayout>} />
              <Route path="/admin/returns/:id" element={<AdminLayout><AdminReturnDetailPage /></AdminLayout>} />
              <Route
                path="/admin/catalog"
                element={<AdminLayout><AdminCatalogPage /></AdminLayout>}
              />
              <Route path="/admin/catalog/products/new" element={<AdminLayout><AdminProductCreatePage /></AdminLayout>} />
              <Route path="/admin/catalog/products/:id/edit" element={<AdminLayout><AdminProductEditPage /></AdminLayout>} />
              <Route path="/admin/catalog/references" element={<AdminLayout><AdminCatalogReferencesPage /></AdminLayout>} />
              <Route
                path="/admin/inventory"
                element={<AdminLayout><AdminInventoryPage /></AdminLayout>}
              />
              <Route
                path="/admin/coupons"
                element={<AdminLayout><AdminCouponsPage /></AdminLayout>}
              />
              <Route
                path="/admin/orders"
                element={<AdminLayout><AdminOrdersPage /></AdminLayout>}
              />
              <Route
                path="/admin/reviews"
                element={<AdminLayout><AdminReviewsPage /></AdminLayout>}
              />
            </Route>
          </Route>

          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  )
}
