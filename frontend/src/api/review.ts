import { api } from './client'
import type {
  AdminReviewPage,
  CreateReviewInput,
  ProductReviewSummary,
  ReviewEligibility,
  ReviewPage,
  ReviewStatus,
} from '../types/review'

export const reviewApi = {
  getProductReviews: (
    productId: string,
    page = 0,
    size = 10,
    sort: 'newest' | 'rating_desc' | 'rating_asc' = 'newest'
  ) =>
    api<ReviewPage>(`/v1/products/${productId}/reviews?page=${page}&size=${size}&sort=${sort}`),

  getProductSummary: (productId: string) =>
    api<ProductReviewSummary>(`/v1/products/${productId}/reviews/summary`),

  getEligibility: (productId: string, orderItemId?: string) => {
    const query = orderItemId ? `?orderItemId=${encodeURIComponent(orderItemId)}` : ''
    return api<ReviewEligibility>(`/v1/products/${productId}/reviews/eligibility${query}`)
  },

  createReview: (input: CreateReviewInput) =>
    api<{ id: string; status: ReviewStatus }>(`/v1/reviews`, {
      method: 'POST',
      body: JSON.stringify(input),
    }),

  getAdminReviews: (status?: ReviewStatus, page = 0, size = 20) => {
    const params = new URLSearchParams({ page: String(page), size: String(size) })
    if (status) params.set('status', status)
    return api<AdminReviewPage>(`/v1/admin/reviews?${params.toString()}`)
  },

  updateStatus: (reviewId: string, status: 'APPROVED' | 'REJECTED') =>
    api<void>(`/v1/admin/reviews/${reviewId}/status`, {
      method: 'PUT',
      body: JSON.stringify({ status }),
    }),
}
