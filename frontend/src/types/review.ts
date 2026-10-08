import type { Page } from './catalog'

export type ReviewStatus = 'PENDING' | 'APPROVED' | 'REJECTED'

export type Review = {
  id: string
  productId: string
  orderItemId?: string | null
  authorName?: string | null
  authorAvatar?: string | null
  rating: number
  content?: string | null
  createdAt: string
}

export type AdminReview = {
  id: string
  productId: string
  userId: string
  orderItemId?: string | null
  userEmail: string
  userFullName?: string | null
  rating: number
  content?: string | null
  status: ReviewStatus
  createdAt: string
  updatedAt: string
}

export type ProductReviewSummary = {
  productId: string
  avgRating: number
  reviewCount: number
  ratingBreakdown: Record<number, number>
}

export type ReviewEligibility = {
  eligible: boolean
  orderItemId?: string | null
  reasonCode?: string | null
}

export type CreateReviewInput = {
  productId: string
  orderItemId?: string
  rating: number
  content?: string
}

export type ReviewPage = Page<Review>
export type AdminReviewPage = Page<AdminReview>
