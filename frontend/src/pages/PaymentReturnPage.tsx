import { Link, useSearchParams } from 'react-router-dom'
import { StoreLayout } from '../components/StoreLayout'

type ReturnState = 'success' | 'cancelled' | 'failed'

const content: Record<ReturnState, { eyebrow: string; title: string; description: string; tone: string }> = {
  success: {
    eyebrow: 'Giao dịch đã được ghi nhận',
    title: 'Thanh toán thành công!',
    description: 'Đơn hàng đang được cập nhật từ xác nhận bảo mật của ZaloPay.',
    tone: 'border-emerald-600 bg-emerald-50 text-emerald-900',
  },
  cancelled: {
    eyebrow: 'Thanh toán chưa hoàn tất',
    title: 'Bạn đã hủy thanh toán.',
    description: 'Đơn hàng đang chờ thanh toán. Bạn có thể kiểm tra lại trong danh sách đơn hàng.',
    tone: 'border-amber-500 bg-amber-50 text-amber-950',
  },
  failed: {
    eyebrow: 'Giao dịch không thành công',
    title: 'Thanh toán thất bại.',
    description: 'Đơn hàng chưa được thanh toán. Vui lòng kiểm tra trạng thái trước khi thử lại.',
    tone: 'border-red-600 bg-red-50 text-red-900',
  },
}

function returnState(status: string | null): ReturnState {
  if (status === '1') return 'success'
  if (status === '-49') return 'cancelled'
  return 'failed'
}

export function PaymentReturnPage() {
  const [params] = useSearchParams()
  const providerReturn = {
    status: params.get('status'),
    appTransId: params.get('apptransid'),
    amount: params.get('amount'),
    appId: params.get('appid'),
    checksum: params.get('checksum'),
  }
  const result = content[returnState(providerReturn.status)]
  const parsedAmount = Number(providerReturn.amount)
  const displayAmount = Number.isFinite(parsedAmount) && parsedAmount > 0
    ? new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(parsedAmount)
    : null

  return (
    <StoreLayout>
      <main className="mx-auto flex min-h-[60dvh] max-w-3xl items-center px-5 py-16">
        <section className={`w-full border-l-4 p-6 sm:p-10 ${result.tone}`} aria-live="polite">
          <p className="text-xs font-bold uppercase tracking-[.18em]">{result.eyebrow}</p>
          <h1 className="mt-3 font-display text-3xl font-bold text-ink sm:text-4xl">{result.title}</h1>
          <p className="mt-4 max-w-xl leading-7">{result.description}</p>
          {providerReturn.appTransId && (
            <p className="mt-5 text-sm">
              Mã tham chiếu: <strong className="font-mono">{providerReturn.appTransId}</strong>
            </p>
          )}
          {displayAmount && <p className="mt-1 text-sm">Số tiền: <strong>{displayAmount}</strong></p>}
          <div className="mt-8 flex flex-wrap gap-3">
            <Link className="rounded-md bg-primary px-5 py-3 font-bold text-white no-underline" to="/account/orders">
              Xem đơn hàng
            </Link>
            <Link className="rounded-md border border-line bg-white px-5 py-3 font-bold text-ink no-underline" to="/">
              Về cửa hàng
            </Link>
          </div>
        </section>
      </main>
    </StoreLayout>
  )
}
