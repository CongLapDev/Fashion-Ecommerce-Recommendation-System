import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { AuthProvider } from '../auth/AuthContext'
import { CartProvider } from '../cart/CartProvider'
import { ProductCard } from '../components/ProductCard'
import type { Product } from '../types/catalog'

function productWithRating(avgRating: number, reviewCount: number): Product {
  return {
    id: 'product-1',
    name: 'Áo sơ mi linen',
    slug: 'ao-so-mi-linen',
    status: 'ACTIVE',
    basePrice: 590000,
    avgRating,
    reviewCount,
    totalSold: 12,
    createdAt: '2026-10-09T00:00:00Z',
    category: {
      id: 'category-1',
      name: 'Sơ mi',
      slug: 'ao-so-mi-nam',
      sortOrder: 1,
      active: true,
    },
    brand: {
      id: 'brand-1',
      name: 'HCL Fashion',
      slug: 'hcl-fashion',
      active: true,
    },
    variants: [],
    images: [],
    tags: [],
  }
}

function renderCard(product: Product) {
  return render(
    <MemoryRouter>
      <AuthProvider>
        <CartProvider><ProductCard product={product} /></CartProvider>
      </AuthProvider>
    </MemoryRouter>
  )
}

describe('ProductCard rating summary', () => {
  const originalFetch = global.fetch

  beforeEach(() => {
    localStorage.clear()
    sessionStorage.clear()
  })

  afterEach(() => {
    global.fetch = originalFetch
    vi.restoreAllMocks()
  })

  it('shows visual stars, numeric average, and the real approved review count', () => {
    renderCard(productWithRating(4.76, 100))

    expect(screen.getByLabelText('4,8 trên 5 sao từ 100 đánh giá')).toBeInTheDocument()
    expect(screen.getByText('★★★★★')).toHaveAttribute('aria-hidden', 'true')
    expect(screen.getByText('4,8')).toBeInTheDocument()
    expect(screen.getByText('(100 đánh giá)')).toBeInTheDocument()
  })

  it('does not present a fake score when the product has no approved reviews', () => {
    renderCard(productWithRating(0, 0))

    expect(screen.getByText('Chưa có đánh giá')).toBeInTheDocument()
    expect(screen.queryByText('(0 đánh giá)')).not.toBeInTheDocument()
  })

  it('loads the active variant lazily instead of treating an empty list summary as out of stock', async () => {
    const summary = productWithRating(4.5, 8)
    global.fetch = vi.fn().mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({
        success: true,
        data: {
          ...summary,
          variants: [{
            id: 'variant-1',
            sku: 'SHIRT-01',
            price: 590000,
            active: true,
          }],
        },
      }),
    }) as typeof fetch

    renderCard(summary)
    const quickAdd = screen.getByRole('button', { name: 'Thêm nhanh +' })
    expect(quickAdd).toBeEnabled()
    fireEvent.click(quickAdd)

    expect(await screen.findByRole('dialog', { name: 'Đã thêm sản phẩm vào giỏ hàng' })).toBeInTheDocument()
    await waitFor(() => expect(global.fetch).toHaveBeenCalledWith(
      expect.stringContaining('/v1/products/ao-so-mi-linen'),
      expect.any(Object)
    ))
  })
})
