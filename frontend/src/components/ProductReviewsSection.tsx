import { useCallback, useEffect, useState } from 'react'
import { reviewApi } from '../api/review'
import { useAuth } from '../auth/auth-context'
import type {
  ProductReviewSummary,
  Review,
  ReviewEligibility,
} from '../types/review'
import { getErrorMessage } from '../utils/errors.js'

interface ProductReviewsSectionProps {
  productId: string
  initialOrderItemId?: string | null
}

export function ProductReviewsSection({
  productId,
  initialOrderItemId,
}: ProductReviewsSectionProps) {
  const auth = useAuth()

  // Summary state
  const [summary, setSummary] = useState<ProductReviewSummary | null>(null)
  const [summaryLoading, setSummaryLoading] = useState(true)

  // Reviews list state
  const [reviews, setReviews] = useState<Review[]>([])
  const [reviewsLoading, setReviewsLoading] = useState(true)
  const [reviewsError, setReviewsError] = useState('')
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [sort, setSort] = useState<'newest' | 'rating_desc' | 'rating_asc'>('newest')

  // Eligibility & Form state
  const [eligibility, setEligibility] = useState<ReviewEligibility | null>(null)
  const [eligibilityLoading, setEligibilityLoading] = useState(false)
  const [rating, setRating] = useState<number>(5)
  const [hoverRating, setHoverRating] = useState<number | null>(null)
  const [content, setContent] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [submitSuccess, setSubmitSuccess] = useState(false)
  const [submitError, setSubmitError] = useState('')

  // 1. Load Summary
  const loadSummary = useCallback(() => {
    setSummaryLoading(true)
    reviewApi
      .getProductSummary(productId)
      .then(setSummary)
      .catch(() => {})
      .finally(() => setSummaryLoading(false))
  }, [productId])

  // 2. Load Reviews
  const loadReviews = useCallback(() => {
    setReviewsLoading(true)
    setReviewsError('')
    reviewApi
      .getProductReviews(productId, page, 5, sort)
      .then(res => {
        setReviews(res.content)
        setTotalPages(res.totalPages)
      })
      .catch(err => {
        setReviewsError(getErrorMessage(err))
      })
      .finally(() => setReviewsLoading(false))
  }, [productId, page, sort])

  // 3. Load Eligibility
  const checkEligibility = useCallback(() => {
    if (!auth.authenticated) {
      setEligibility(null)
      return
    }
    setEligibilityLoading(true)
    reviewApi
      .getEligibility(productId, initialOrderItemId || undefined)
      .then(setEligibility)
      .catch(() => setEligibility({ eligible: false }))
      .finally(() => setEligibilityLoading(false))
  }, [auth.authenticated, productId, initialOrderItemId])

  useEffect(() => {
    loadSummary()
  }, [loadSummary])

  useEffect(() => {
    loadReviews()
  }, [loadReviews])

  useEffect(() => {
    checkEligibility()
  }, [checkEligibility])

  // Submit review handler
  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setSubmitting(true)
    setSubmitError('')
    try {
      await reviewApi.createReview({
        productId,
        orderItemId: eligibility?.orderItemId || initialOrderItemId || undefined,
        rating,
        content: content.trim() || undefined,
      })
      setSubmitSuccess(true)
      setContent('')
      // Recheck eligibility (now user has reviewed, so not eligible again)
      setEligibility({ eligible: false, reasonCode: 'ALREADY_REVIEWED' })
    } catch (err) {
      setSubmitError(getErrorMessage(err))
    } finally {
      setSubmitting(false)
    }
  }

  // Star display helper
  const renderStars = (score: number) => {
    return (
      <div className="flex items-center gap-0.5 text-amber-400" aria-label={`${score} trên 5 sao`}>
        {[1, 2, 3, 4, 5].map(star => (
          <span key={star} className="text-base select-none">
            {star <= Math.round(score) ? '★' : '☆'}
          </span>
        ))}
      </div>
    )
  }

  return (
    <section className="mt-12 border-t border-line pt-10" aria-labelledby="reviews-heading">
      <h2 id="reviews-heading" className="text-2xl font-bold tracking-tight text-ink mb-6">
        Đánh giá & Nhận xét
      </h2>

      {/* Summary Block */}
      {summaryLoading ? (
        <div className="text-sm text-muted animate-pulse">Đang tải thống kê đánh giá…</div>
      ) : summary && (
        <div className="mb-10 grid grid-cols-1 md:grid-cols-3 gap-6 p-6 bg-panel rounded-lg border border-line">
          {/* Overall score */}
          <div className="flex flex-col items-center justify-center text-center border-b md:border-b-0 md:border-r border-line pb-4 md:pb-0 md:pr-6">
            <span className="text-5xl font-extrabold text-ink tracking-tight">
              {summary.avgRating > 0 ? summary.avgRating.toFixed(1) : '0.0'}
            </span>
            <div className="my-2">{renderStars(summary.avgRating)}</div>
            <p className="text-sm text-muted">
              {summary.reviewCount} lượt đánh giá được phê duyệt
            </p>
          </div>

          {/* Breakdown bars */}
          <div className="md:col-span-2 flex flex-col justify-center space-y-2">
            {[5, 4, 3, 2, 1].map(stars => {
              const count = summary.ratingBreakdown[stars] || 0
              const percent = summary.reviewCount > 0 ? Math.round((count / summary.reviewCount) * 100) : 0
              return (
                <div key={stars} className="flex items-center gap-3 text-xs text-muted">
                  <span className="w-12 font-medium text-ink flex items-center justify-end gap-1">
                    {stars} <span className="text-amber-400">★</span>
                  </span>
                  <div className="flex-1 h-2 bg-slate-200 rounded-full overflow-hidden">
                    <div
                      className="h-full bg-amber-400 rounded-full transition-all duration-300"
                      style={{ width: `${percent}%` }}
                    />
                  </div>
                  <span className="w-10 text-right font-medium">{count}</span>
                </div>
              )
            })}
          </div>
        </div>
      )}

      {/* Write Review Section */}
      <div className="mb-10 p-6 bg-white rounded-lg border border-line shadow-sm">
        <h3 className="text-lg font-bold text-ink mb-3">Viết đánh giá của bạn</h3>

        {!auth.authenticated ? (
          <div className="space-y-3">
            <p className="text-sm text-muted">
              Vui lòng đăng nhập bằng tài khoản đã mua sản phẩm để viết đánh giá.
            </p>
            <button
              type="button"
              onClick={() => auth.requireAuth({ intent: 'review' })}
              className="inline-flex items-center justify-center bg-primary text-white font-bold py-2 px-5 rounded text-xs hover:bg-primary-dark transition-colors uppercase tracking-wider"
            >
              Đăng nhập để viết đánh giá
            </button>
          </div>
        ) : eligibilityLoading ? (
          <p className="text-sm text-muted">Đang kiểm tra điều kiện đánh giá…</p>
        ) : submitSuccess ? (
          <div className="p-4 bg-emerald-50 border border-emerald-200 text-emerald-800 rounded text-sm">
            ✓ <strong>Cảm ơn bạn!</strong> Đánh giá của bạn đã được ghi nhận và đang chờ ban quản trị xét duyệt trước khi hiển thị công khai.
          </div>
        ) : eligibility?.eligible ? (
          <form onSubmit={handleSubmit} className="space-y-4">
            {submitError && (
              <div className="notice error text-sm" role="alert">
                {submitError}
              </div>
            )}

            <div>
              <label className="block text-sm font-semibold text-ink mb-1.5">
                Đánh giá số sao
              </label>
              <div className="flex items-center gap-1" role="radiogroup" aria-label="Chọn số sao">
                {[1, 2, 3, 4, 5].map(star => {
                  const active = (hoverRating ?? rating) >= star
                  return (
                    <button
                      key={star}
                      type="button"
                      onClick={() => setRating(star)}
                      onMouseEnter={() => setHoverRating(star)}
                      onMouseLeave={() => setHoverRating(null)}
                      className={`text-2xl transition-transform hover:scale-110 focus:outline-none ${
                        active ? 'text-amber-400' : 'text-slate-300'
                      }`}
                      aria-label={`${star} sao`}
                      role="radio"
                      aria-checked={rating === star}
                    >
                      ★
                    </button>
                  )
                })}
                <span className="ml-3 text-sm font-medium text-ink">
                  {rating} / 5 sao
                </span>
              </div>
            </div>

            <div>
              <label htmlFor="review-content" className="block text-sm font-semibold text-ink mb-1.5">
                Nội dung nhận xét (tùy chọn)
              </label>
              <textarea
                id="review-content"
                rows={4}
                maxLength={1000}
                value={content}
                onChange={e => setContent(e.target.value)}
                placeholder="Chia sẻ trải nghiệm của bạn về chất liệu, kiểu dáng và độ vừa vặn của sản phẩm…"
                className="w-full rounded border border-line p-3 text-sm text-ink focus:border-primary focus:outline-none"
              />
              <div className="text-right text-xs text-muted mt-1">
                {content.length}/1000 ký tự
              </div>
            </div>

            <button
              type="submit"
              disabled={submitting}
              className="inline-flex items-center justify-center bg-primary text-white font-bold py-2.5 px-6 rounded text-sm hover:bg-primary-dark transition-colors disabled:opacity-50"
            >
              {submitting ? 'Đang gửi…' : 'Gửi đánh giá'}
            </button>
          </form>
        ) : (
          <p className="text-sm text-muted">
            {eligibility?.reasonCode === 'ALREADY_REVIEWED'
              ? 'Bạn đã đánh giá sản phẩm này rồi.'
              : eligibility?.reasonCode === 'ORDER_ITEM_ALREADY_REVIEWED'
              ? 'Mục đơn hàng này đã được đánh giá.'
              : 'Chỉ khách hàng đã mua và nhận đơn hàng (Đã giao hàng hoặc Hoàn thành) mới có thể gửi đánh giá cho sản phẩm này.'}
          </p>
        )}
      </div>

      {/* Reviews List & Controls */}
      <div>
        <div className="flex flex-wrap items-center justify-between gap-4 mb-6">
          <h3 className="text-lg font-bold text-ink">
            Nhận xét từ khách hàng ({summary?.reviewCount ?? 0})
          </h3>

          <div className="flex items-center gap-2 text-sm">
            <label htmlFor="review-sort" className="text-muted">
              Sắp xếp:
            </label>
            <select
              id="review-sort"
              value={sort}
              onChange={e => {
                setSort(e.target.value as 'newest' | 'rating_desc' | 'rating_asc')
                setPage(0)
              }}
              className="rounded border border-line bg-white px-3 py-1.5 text-sm text-ink focus:outline-none"
            >
              <option value="newest">Mới nhất</option>
              <option value="rating_desc">Đánh giá cao nhất</option>
              <option value="rating_asc">Đánh giá thấp nhất</option>
            </select>
          </div>
        </div>

        {reviewsError && (
          <div className="notice error text-sm mb-4" role="alert">
            {reviewsError}
          </div>
        )}

        {reviewsLoading ? (
          <div className="text-sm text-muted py-8 text-center animate-pulse">
            Đang tải danh sách đánh giá…
          </div>
        ) : reviews.length === 0 ? (
          <div className="text-center py-12 bg-panel rounded border border-line text-sm text-muted">
            Chưa có đánh giá nào cho sản phẩm này. Hãy là người đầu tiên đánh giá!
          </div>
        ) : (
          <div className="space-y-4">
            {reviews.map(review => (
              <article
                key={review.id}
                className="p-5 bg-white rounded-lg border border-line shadow-sm space-y-2.5"
              >
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-3">
                    {review.authorAvatar ? (
                      <img
                        src={review.authorAvatar}
                        alt=""
                        className="w-9 h-9 rounded-full object-cover"
                      />
                    ) : (
                      <div className="w-9 h-9 rounded-full bg-slate-200 text-slate-700 font-bold flex items-center justify-center text-sm">
                        {(review.authorName || 'K')[0].toUpperCase()}
                      </div>
                    )}
                    <div>
                      <div className="font-semibold text-sm text-ink">
                        {review.authorName || 'Khách hàng'}
                      </div>
                      <span className="text-xs text-muted">
                        {new Date(review.createdAt).toLocaleDateString('vi-VN')}
                      </span>
                    </div>
                  </div>
                  {renderStars(review.rating)}
                </div>

                {review.content && (
                  <p className="text-sm text-ink leading-relaxed whitespace-pre-line pt-1">
                    {review.content}
                  </p>
                )}
              </article>
            ))}

            {/* Pagination */}
            {totalPages > 1 && (
              <div className="flex items-center justify-center gap-3 pt-6">
                <button
                  type="button"
                  onClick={() => setPage(p => Math.max(p - 1, 0))}
                  disabled={page === 0}
                  className="px-3 py-1.5 border border-line rounded text-sm font-medium disabled:opacity-40 hover:bg-panel transition-colors"
                >
                  Trang trước
                </button>
                <span className="text-sm text-muted">
                  Trang {page + 1} / {totalPages}
                </span>
                <button
                  type="button"
                  onClick={() => setPage(p => Math.min(p + 1, totalPages - 1))}
                  disabled={page >= totalPages - 1}
                  className="px-3 py-1.5 border border-line rounded text-sm font-medium disabled:opacity-40 hover:bg-panel transition-colors"
                >
                  Trang sau
                </button>
              </div>
            )}
          </div>
        )}
      </div>
    </section>
  )
}
