import { useCallback, useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { reviewApi } from '../api/review'
import type { AdminReview, AdminReviewPage, ReviewStatus } from '../types/review'
import { getErrorMessage } from '../utils/errors.js'

const pageSize = 20

const statusTabs: Array<{ label: string; value: ReviewStatus | '' }> = [
  { label: 'Tất cả', value: '' },
  { label: 'Chờ duyệt', value: 'PENDING' },
  { label: 'Đã duyệt', value: 'APPROVED' },
  { label: 'Từ chối', value: 'REJECTED' },
]

export function AdminReviewsPage() {
  const [params] = useSearchParams()
  return <AdminReviews key={params.toString()} initialStatus={params.get('status')} />
}
function AdminReviews({ initialStatus }: { initialStatus: string | null }) {
  const [result, setResult] = useState<AdminReviewPage | null>(null)
  const [status, setStatus] = useState<ReviewStatus | ''>(() => initialStatus && ['PENDING','APPROVED','REJECTED'].includes(initialStatus) ? initialStatus as ReviewStatus : 'PENDING')
  const [page, setPage] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  // Confirmation modal state
  const [pendingAction, setPendingAction] = useState<{
    review: AdminReview
    targetStatus: 'APPROVED' | 'REJECTED'
  } | null>(null)
  const [actionBusy, setActionBusy] = useState(false)

  const load = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const data = await reviewApi.getAdminReviews(status || undefined, page, pageSize)
      setResult(data)
    } catch (cause) {
      setError(getErrorMessage(cause))
    } finally {
      setLoading(false)
    }
  }, [status, page])

  useEffect(() => {
    void load()
  }, [load])

  async function handleConfirmStatus() {
    if (!pendingAction || actionBusy) return
    setActionBusy(true)
    setError('')
    setNotice('')
    try {
      await reviewApi.updateStatus(pendingAction.review.id, pendingAction.targetStatus)
      setNotice(
        pendingAction.targetStatus === 'APPROVED'
          ? 'Đã phê duyệt đánh giá thành công.'
          : 'Đã từ chối đánh giá thành công.'
      )
      setPendingAction(null)
      // Refresh list to update UI accurately
      await load()
    } catch (cause) {
      setError(getErrorMessage(cause))
    } finally {
      setActionBusy(false)
    }
  }

  const renderStars = (score: number) => (
    <span className="text-amber-500 font-medium select-none" aria-label={`${score} sao`}>
      {'★'.repeat(score)}{'☆'.repeat(5 - score)}
    </span>
  )

  const getStatusBadge = (st: ReviewStatus) => {
    switch (st) {
      case 'PENDING':
        return (
          <span className="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold bg-amber-100 text-amber-800">
            Chờ duyệt
          </span>
        )
      case 'APPROVED':
        return (
          <span className="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold bg-emerald-100 text-emerald-800">
            Đã duyệt
          </span>
        )
      case 'REJECTED':
        return (
          <span className="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold bg-rose-100 text-rose-800">
            Từ chối
          </span>
        )
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-ink">Quản lý Đánh giá</h1>
          <p className="text-sm text-muted">Duyệt và kiểm soát các nhận xét của khách hàng</p>
        </div>
      </div>

      {/* Tabs */}
      <div className="flex border-b border-line gap-2 overflow-x-auto">
        {statusTabs.map(tab => (
          <button
            key={tab.value}
            type="button"
            onClick={() => {
              setStatus(tab.value)
              setPage(0)
            }}
            className={`px-4 py-2.5 text-sm font-semibold border-b-2 transition-colors whitespace-nowrap ${
              status === tab.value
                ? 'border-primary text-primary'
                : 'border-transparent text-muted hover:text-ink'
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {notice && (
        <div className="p-3 bg-emerald-50 border border-emerald-200 text-emerald-800 rounded text-sm" role="status">
          {notice}
        </div>
      )}
      {error && (
        <div className="notice error text-sm" role="alert">
          {error}
        </div>
      )}

      {/* Table & List */}
      <div className="bg-white rounded-lg border border-line overflow-hidden shadow-sm">
        {loading ? (
          <div className="p-12 text-center text-sm text-muted animate-pulse">
            Đang tải dữ liệu đánh giá…
          </div>
        ) : !result || result.content.length === 0 ? (
          <div className="p-12 text-center text-sm text-muted">
            Không có đánh giá nào phù hợp với bộ lọc hiện tại.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-panel border-b border-line text-xs font-semibold text-muted uppercase">
                <tr>
                  <th className="px-4 py-3">Khách hàng</th>
                  <th className="px-4 py-3">Mã SP</th>
                  <th className="px-4 py-3">Đánh giá</th>
                  <th className="px-4 py-3 min-w-[240px]">Nội dung</th>
                  <th className="px-4 py-3">Thời gian</th>
                  <th className="px-4 py-3">Trạng thái</th>
                  <th className="px-4 py-3 text-right">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-line">
                {result.content.map(review => (
                  <tr key={review.id} className="hover:bg-slate-50 transition-colors">
                    <td className="px-4 py-3">
                      <div className="font-medium text-ink">{review.userFullName || 'Khách hàng'}</div>
                      <div className="text-xs text-muted font-mono">{review.userEmail}</div>
                    </td>
                    <td className="px-4 py-3">
                      <span className="font-mono text-xs text-muted" title={review.productId}>
                        {review.productId.substring(0, 8)}…
                      </span>
                    </td>
                    <td className="px-4 py-3 whitespace-nowrap">
                      {renderStars(review.rating)}
                      <span className="ml-1 text-xs text-muted font-semibold">({review.rating})</span>
                    </td>
                    <td className="px-4 py-3">
                      <p className="text-sm text-ink max-w-md line-clamp-3 leading-relaxed">
                        {review.content || <em className="text-muted">(Không có lời bình)</em>}
                      </p>
                    </td>
                    <td className="px-4 py-3 whitespace-nowrap text-xs text-muted">
                      {new Date(review.createdAt).toLocaleDateString('vi-VN')}
                      <br />
                      {new Date(review.createdAt).toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit' })}
                    </td>
                    <td className="px-4 py-3 whitespace-nowrap">
                      {getStatusBadge(review.status)}
                    </td>
                    <td className="px-4 py-3 whitespace-nowrap text-right">
                      {review.status === 'PENDING' ? (
                        <div className="inline-flex gap-2">
                          <button
                            type="button"
                            onClick={() => setPendingAction({ review, targetStatus: 'APPROVED' })}
                            className="px-2.5 py-1 text-xs font-semibold bg-emerald-600 text-white rounded hover:bg-emerald-700 transition-colors"
                          >
                            Duyệt
                          </button>
                          <button
                            type="button"
                            onClick={() => setPendingAction({ review, targetStatus: 'REJECTED' })}
                            className="px-2.5 py-1 text-xs font-semibold bg-rose-600 text-white rounded hover:bg-rose-700 transition-colors"
                          >
                            Từ chối
                          </button>
                        </div>
                      ) : (
                        <span className="text-xs text-muted italic">Đã khóa</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {/* Pagination */}
        {result && result.totalPages > 1 && (
          <div className="flex items-center justify-between border-t border-line px-4 py-3 bg-panel text-sm">
            <span className="text-muted">
              Hiển thị {result.content.length} trên tổng số {result.totalElements} đánh giá
            </span>
            <div className="flex gap-2">
              <button
                type="button"
                onClick={() => setPage(p => Math.max(p - 1, 0))}
                disabled={page === 0}
                className="px-3 py-1 border border-line rounded bg-white text-sm font-medium disabled:opacity-40 hover:bg-slate-50 transition-colors"
              >
                Trước
              </button>
              <span className="px-2 py-1 text-sm font-semibold">
                {page + 1} / {result.totalPages}
              </span>
              <button
                type="button"
                onClick={() => setPage(p => Math.min(p + 1, result.totalPages - 1))}
                disabled={page >= result.totalPages - 1}
                className="px-3 py-1 border border-line rounded bg-white text-sm font-medium disabled:opacity-40 hover:bg-slate-50 transition-colors"
              >
                Sau
              </button>
            </div>
          </div>
        )}
      </div>

      {/* Confirmation Dialog */}
      {pendingAction && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4"
          role="dialog"
          aria-modal="true"
        >
          <div className="bg-white rounded-lg max-w-md w-full p-6 shadow-xl border border-line space-y-4">
            <h3 className="text-lg font-bold text-ink">
              {pendingAction.targetStatus === 'APPROVED' ? 'Xác nhận duyệt đánh giá' : 'Xác nhận từ chối đánh giá'}
            </h3>
            <p className="text-sm text-muted leading-relaxed">
              {pendingAction.targetStatus === 'APPROVED'
                ? 'Sau khi phê duyệt, nhận xét này sẽ hiển thị công khai trên trang sản phẩm và điểm trung bình đánh giá sẽ được cập nhật.'
                : 'Đánh giá này sẽ bị từ chối và không hiển thị công khai.'}
            </p>
            <div className="bg-panel p-3 rounded border border-line text-sm space-y-1">
              <div><strong>Người gửi:</strong> {pendingAction.review.userFullName} ({pendingAction.review.userEmail})</div>
              <div><strong>Số sao:</strong> {pendingAction.review.rating} / 5</div>
              {pendingAction.review.content && (
                <div className="pt-1 text-muted text-xs italic">
                  "{pendingAction.review.content}"
                </div>
              )}
            </div>

            <div className="flex justify-end gap-3 pt-2">
              <button
                type="button"
                disabled={actionBusy}
                onClick={() => setPendingAction(null)}
                className="px-4 py-2 border border-line rounded text-sm font-medium hover:bg-panel transition-colors disabled:opacity-50"
              >
                Hủy bỏ
              </button>
              <button
                type="button"
                disabled={actionBusy}
                onClick={() => void handleConfirmStatus()}
                className={`px-4 py-2 rounded text-sm font-bold text-white transition-colors disabled:opacity-50 ${
                  pendingAction.targetStatus === 'APPROVED'
                    ? 'bg-emerald-600 hover:bg-emerald-700'
                    : 'bg-rose-600 hover:bg-rose-700'
                }`}
              >
                {actionBusy ? 'Đang lưu…' : pendingAction.targetStatus === 'APPROVED' ? 'Đồng ý duyệt' : 'Xác nhận từ chối'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
