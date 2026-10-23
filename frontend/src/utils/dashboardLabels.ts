export const dashboardMoney = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND', maximumFractionDigits: 2, minimumFractionDigits: 0 })
export const dashboardTime = (value: string) => new Intl.DateTimeFormat('vi-VN', { timeStyle: 'medium', timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date(value))
export const codPendingLink = '/admin/orders?paymentMethod=COD&status=PENDING'
export const dashboardOrderLink = (id: string, code: string) => `/admin/orders?search=${encodeURIComponent(code)}&orderId=${encodeURIComponent(id)}`
