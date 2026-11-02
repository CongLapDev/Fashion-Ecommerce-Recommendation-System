import type { Product } from '../types/catalog'
import type { AdminOrderSummary } from '../types/order'
import type { AdminUser } from '../types/adminUser'
import type { AdminSearchItem } from '../types/adminSearch'
import { statusLabel } from './orderLabels'

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' })
const productStatus = { ACTIVE: 'Đang bán', DRAFT: 'Bản nháp', INACTIVE: 'Tạm ẩn', DISCONTINUED: 'Ngừng kinh doanh' }
const userStatus = { ACTIVE: 'Hoạt động', INACTIVE: 'Chưa kích hoạt', BANNED: 'Đã khóa' }
const normalize = (value: string) => value.normalize('NFD').replace(/\p{M}/gu, '').toLocaleLowerCase('vi').replace(/đ/g, 'd')

export function searchProduct(product: Product, query: string): AdminSearchItem {
  const matches = product.variants.filter(variant => normalize(variant.sku).includes(normalize(query)))
  const skus = (matches.length ? matches : product.variants).slice(0, 2).map(variant => variant.sku)
  return { key: `products-${product.id}`, kind: 'products', title: product.name, detail: skus.length ? skus.join(' · ') : 'Chưa có SKU',
    meta: productStatus[product.status] ?? product.status, href: `/admin/catalog/products/${encodeURIComponent(product.id)}/edit`,
    image: (product.images.find(image => image.primary) ?? product.images[0])?.imageUrl ?? matches[0]?.imageUrl }
}
export function searchOrder(order: AdminOrderSummary): AdminSearchItem {
  return { key: `orders-${order.id}`, kind: 'orders', title: order.orderNumber, detail: order.recipientName,
    meta: `${money.format(order.totalAmount)} · ${statusLabel(order.status)}`, href: `/admin/orders?orderId=${encodeURIComponent(order.id)}` }
}
export function searchUser(user: AdminUser): AdminSearchItem {
  const roles = user.roles.map(role => role === 'ROLE_ADMIN' ? 'Quản trị viên' : role === 'ROLE_CUSTOMER' ? 'Khách hàng' : role)
  return { key: `users-${user.id}`, kind: 'users', title: user.fullName || user.email, detail: user.email,
    meta: `${roles.join(', ')} · ${userStatus[user.status] ?? user.status}`, href: `/admin/users?search=${encodeURIComponent(user.email)}`, image: user.avatarUrl }
}
