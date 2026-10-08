import { useEffect, useState, type ReactNode } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { orderApi } from '../api/order'
import { StoreLayout } from '../components/StoreLayout'
import type { PaymentReturnResponse, ZaloPayReturnPayload } from '../types/order'
import { getErrorMessage } from '../utils/errors.js'

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' })
const POLL_DELAY_MS = 4_000
const MAX_POLL_ATTEMPTS = 3

function payloadFrom(query: string): ZaloPayReturnPayload {
  const params = new URLSearchParams(query)
  return {
    appId: params.get('appid') ?? '',
    appTransId: params.get('apptransid') ?? '',
    pmcid: params.get('pmcid') ?? '',
    bankCode: params.get('bankcode') ?? '',
    amount: params.get('amount') ?? '',
    discountAmount: params.get('discountamount') ?? '',
    status: params.get('status') ?? '',
    checksum: params.get('checksum') ?? '',
  }
}

export function PaymentReturnPage() {
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const query = params.toString()
  const providerStatus = params.get('status') ?? ''
  const cancelledAtProvider = providerStatus === '-49'
  const [result, setResult] = useState<PaymentReturnResponse | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    let stopped = false
    let timer: ReturnType<typeof setTimeout> | undefined
    const payload = payloadFrom(query)

    if (!query) {
      navigate('/account/orders', { replace: true })
      return
    }
    if (!payload.appTransId || !payload.checksum) {
      if (cancelledAtProvider) {
        setResult(null)
        setError('')
        setLoading(false)
        return
      }
      navigate('/account/orders', { replace: true })
      return
    }

    async function verify(attempt: number) {
      try {
        const next = await orderApi.verifyZaloPayReturn(payload)
        if (stopped) return
        setResult(next)
        setError('')
        setLoading(false)
        if (cancelledAtProvider) return
        if (next.paymentStatus === 'PAID') {
          timer = setTimeout(() => navigate(`/account/orders/${next.orderId}`, { replace: true }), 1_500)
          return
        }
        if (next.paymentStatus === 'PENDING' && attempt < MAX_POLL_ATTEMPTS) {
          timer = setTimeout(() => void verify(attempt + 1), POLL_DELAY_MS)
        }
      } catch (cause) {
        if (stopped) return
        setError(cause instanceof TypeError
          ? 'Không thể kết nối tới hệ thống để xác thực giao dịch. Đơn hàng vẫn được lưu; vui lòng mở danh sách đơn hàng để kiểm tra trạng thái mới nhất.'
          : getErrorMessage(cause))
        setLoading(false)
      }
    }

    setResult(null)
    setError('')
    setLoading(true)
    void verify(0)
    return () => {
      stopped = true
      if (timer) clearTimeout(timer)
    }
  }, [cancelledAtProvider, navigate, query])

  if (cancelledAtProvider) {
    return <StoreLayout>
      <main className="mx-auto flex min-h-[60dvh] max-w-3xl items-center px-5 py-16">
        <StatusCard
          tone="border-amber-500 bg-amber-50 text-amber-950"
          eyebrow="ZaloPay"
          title="Giao dịch thanh toán chưa hoàn tất"
          description="Đơn hàng của bạn vẫn được lưu ở trạng thái Chờ thanh toán trong 15 phút. Bạn có thể mở lại đơn hàng để tiếp tục thanh toán trước khi hết hạn."
          result={result ?? undefined}
          actions={<>
            <Link
              className="rounded-md bg-primary px-5 py-3 font-bold text-white no-underline"
              to={result ? `/account/orders/${result.orderId}` : '/account/orders'}
            >
              {result ? 'Xem đơn hàng & Thanh toán lại' : 'Xem đơn hàng của tôi'}
            </Link>
            <Link className="rounded-md border border-line bg-white px-5 py-3 font-bold text-ink no-underline" to="/">
              Tiếp tục mua sắm
            </Link>
          </>}
        />
      </main>
    </StoreLayout>
  }

  return (
    <StoreLayout>
      <main className="mx-auto flex min-h-[60dvh] max-w-3xl items-center px-5 py-16">
        {loading && <StatusCard
          tone="border-sky-600 bg-sky-50 text-sky-950"
          eyebrow="ZaloPay"
          title="Đang xác thực giao dịch với hệ thống..."
          description="Vui lòng giữ nguyên trang này trong khi hệ thống kiểm tra trạng thái thanh toán."
        />}
        {!loading && error && <StatusCard
          tone="border-red-600 bg-red-50 text-red-950"
          eyebrow="Không thể xác thực"
          title="Không thể xác thực thông tin giao dịch"
          description={error}
          actions={<>
            <Link className="rounded-md bg-primary px-5 py-3 font-bold text-white no-underline" to="/account/orders">
              Về danh sách đơn hàng
            </Link>
            <Link className="rounded-md border border-line bg-white px-5 py-3 font-bold text-ink no-underline" to="/">
              Trở về trang chủ
            </Link>
          </>}
        />}
        {!loading && !error && result && <ResultCard result={result} />}
      </main>
    </StoreLayout>
  )
}

function ResultCard({ result }: { result: PaymentReturnResponse }) {
  if (result.paymentStatus === 'PAID') {
    return <StatusCard
      tone="border-emerald-600 bg-emerald-50 text-emerald-950"
      eyebrow="Giao dịch đã được xác nhận"
      title="Thanh toán thành công"
      description={`Đơn ${result.orderNumber} đã được ZaloPay xác nhận thanh toán.`}
      result={result}
      actions={<OrderLink result={result} label="Xem chi tiết đơn hàng" />}
    />
  }

  if (result.paymentStatus === 'PENDING') {
    return <StatusCard
      tone="border-amber-500 bg-amber-50 text-amber-950"
      eyebrow="Giao dịch chưa có kết quả cuối"
      title="Đang đối soát thanh toán"
      description={`Giao dịch cho đơn ${result.orderNumber} đang được ZaloPay xử lý. Nếu bạn đã bị trừ tiền, vui lòng không thanh toán lại. Hệ thống sẽ tự động cập nhật ngay khi nhận được phản hồi.`}
      result={result}
      actions={<OrderLink result={result} label="Kiểm tra đơn hàng" />}
    />
  }

  const description = result.paymentStatus === 'REFUNDED'
    ? `Đơn ${result.orderNumber} đã hủy sau khi ghi nhận thanh toán và cần được xử lý hoàn tiền.`
    : `Thanh toán cho đơn ${result.orderNumber} chưa thành công. Bạn có thể xem đơn để kiểm tra trạng thái hiện tại.`
  return <StatusCard
    tone="border-red-600 bg-red-50 text-red-950"
    eyebrow="Giao dịch không hoàn tất"
    title="Thanh toán chưa thành công"
    description={description}
    result={result}
    actions={<>
      <OrderLink result={result} label="Xem đơn hàng" />
      <Link className="rounded-md border border-line bg-white px-5 py-3 font-bold text-ink no-underline" to="/">
        Mua sắm tiếp
      </Link>
    </>}
  />
}

function OrderLink({ result, label }: { result: PaymentReturnResponse; label: string }) {
  return <Link
    className="rounded-md bg-primary px-5 py-3 font-bold text-white no-underline"
    to={`/account/orders/${result.orderId}`}
  >
    {label}
  </Link>
}

function StatusCard({ tone, eyebrow, title, description, result, actions }: {
  tone: string
  eyebrow: string
  title: string
  description: string
  result?: PaymentReturnResponse
  actions?: ReactNode
}) {
  return <section className={`w-full border-l-4 p-6 sm:p-10 ${tone}`} aria-live="polite">
    <p className="text-xs font-bold uppercase tracking-[.18em]">{eyebrow}</p>
    <h1 className="mt-3 font-display text-3xl font-bold text-ink sm:text-4xl">{title}</h1>
    <p className="mt-4 max-w-2xl leading-7">{description}</p>
    {result && <dl className="mt-6 grid gap-2 text-sm sm:grid-cols-2">
      <div><dt className="text-muted">Mã đơn hàng</dt><dd className="font-bold">{result.orderNumber}</dd></div>
      <div><dt className="text-muted">Tổng tiền</dt><dd className="font-bold">{money.format(result.totalAmount)}</dd></div>
    </dl>}
    {actions && <div className="mt-8 flex flex-wrap gap-3">{actions}</div>}
  </section>
}
