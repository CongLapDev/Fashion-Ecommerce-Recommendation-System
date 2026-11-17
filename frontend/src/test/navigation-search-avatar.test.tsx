import { describe, it, expect, beforeEach, vi, afterEach } from 'vitest'
import { render, screen, fireEvent, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { AuthProvider } from '../auth/AuthContext'
import { HomePage } from '../pages/HomePage'
import { ProductsPage } from '../pages/ProductsPage'
import { ProfilePage } from '../pages/ProfilePage'
import { tokens } from '../api/client'

const FEATURED_CATEGORY_SLUGS_FOR_TEST = [
  'ao-thun-nam',
  'ao-so-mi-nam',
  'quan-dai-nam',
  'dam-nu',
  'chan-vay',
  'phu-kien-thoi-trang-nam',
]

function createFakeToken(roles: string[] = ['ROLE_CUSTOMER']): string {
  const header = btoa(JSON.stringify({ alg: 'HS256', typ: 'JWT' }))
  const payload = btoa(JSON.stringify({ sub: 'user-1', roles, exp: Math.floor(Date.now() / 1000) + 3600 }))
  return `${header}.${payload}.signature`
}

describe('P1 Navigation, Search & Profile Avatar Hardening', () => {
  const originalFetch = global.fetch

  beforeEach(() => {
    sessionStorage.clear()
    localStorage.clear()
    vi.restoreAllMocks()
  })

  afterEach(() => {
    global.fetch = originalFetch
  })

  it('HomePage hero does not contain a duplicate search bar and has correct CTAs', async () => {
    global.fetch = vi.fn().mockImplementation(async (url: string) => {
      const urlStr = String(url)
      if (urlStr.includes('/categories')) {
        return { ok: true, status: 200, json: async () => ({ success: true, data: [] }) }
      }
      if (urlStr.includes('/brands')) {
        return { ok: true, status: 200, json: async () => ({ success: true, data: [] }) }
      }
      if (urlStr.includes('/products')) {
        return {
          ok: true,
          status: 200,
          json: async () => ({
            success: true,
            data: { content: [], totalElements: 0, totalPages: 0, page: 0, last: true },
          }),
        }
      }
      return { ok: true, status: 200, json: async () => ({ success: true, data: {} }) }
    })

    render(
      <MemoryRouter initialEntries={['/']}>
        <AuthProvider>
          <HomePage />
        </AuthProvider>
      </MemoryRouter>
    )

    // Check eyebrow and headline
    expect(await screen.findByText('Phong cách mỗi ngày')).toBeInTheDocument()
    expect(screen.getByText('Thời trang hợp nhịp sống Việt')).toBeInTheDocument()

    // Hero CTAs
    const newestCta = screen.getByRole('link', { name: 'Khám phá ngay' })
    expect(newestCta).toHaveAttribute('href', '/products?sort=newest')

    const popularCta = screen.getByRole('link', { name: 'Sản phẩm bán chạy' })
    expect(popularCta).toHaveAttribute('href', '/products?sort=popular')

    expect(screen.queryByRole('button', { name: 'Tạm dừng' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Tiếp tục' })).not.toBeInTheDocument()

    // Ensure hero does NOT have a search input inside hero section (only 1 search exists in header)
    const allSearchInputs = screen.queryAllByRole('searchbox')
    expect(allSearchInputs.length).toBeLessThanOrEqual(1)
  })

  it('HomePage shows six product-type categories with generated circular cutouts', async () => {
    const categories = [
      'giay-dep-nam',
      'giay-dep-nu',
      'phu-kien-thoi-trang-nam',
      'quan-dai-nam',
      'thoi-trang-nam',
      'thoi-trang-nu',
      'chan-vay',
      'giay-sandals-nu',
      'ao-so-mi-nam',
      'ao-thun-nam',
      'dam-nu',
    ].map((slug, index) => ({
      id: `category-${index}`,
      name: slug,
      slug,
      sortOrder: index,
      active: true,
    }))

    global.fetch = vi.fn().mockImplementation(async (url: string) => {
      const urlStr = String(url)
      if (urlStr.includes('/categories')) {
        return { ok: true, status: 200, json: async () => ({ success: true, data: categories }) }
      }
      if (urlStr.includes('/brands')) {
        return { ok: true, status: 200, json: async () => ({ success: true, data: [] }) }
      }
      return {
        ok: true,
        status: 200,
        json: async () => ({
          success: true,
          data: { content: [], totalElements: 0, totalPages: 0, page: 0, last: true },
        }),
      }
    })

    render(
      <MemoryRouter initialEntries={['/']}>
        <AuthProvider>
          <HomePage />
        </AuthProvider>
      </MemoryRouter>
    )

    const categoryNav = await screen.findByRole('navigation', { name: 'Danh mục sản phẩm nổi bật' })
    const categoryLinks = FEATURED_CATEGORY_SLUGS_FOR_TEST.map((slug) =>
      categoryNav.querySelector(`a[href*="${categories.find(category => category.slug === slug)?.id}"]`)
    )

    expect(categoryLinks).toHaveLength(6)
    expect(categoryLinks.every(Boolean)).toBe(true)
    expect(screen.queryByText('Khám phá theo phong cách')).not.toBeInTheDocument()
    expect(categoryNav.querySelectorAll('a')).toHaveLength(6)
    expect(categoryNav.querySelector('a[aria-label="Xem danh mục Nữ"]')).not.toBeInTheDocument()
    expect(categoryNav.querySelector('a[aria-label="Xem danh mục Nam"]')).not.toBeInTheDocument()
    const tshirtImage = screen.getByRole('link', { name: 'Xem danh mục Áo thun' }).querySelector('img')
    expect(tshirtImage).toHaveAttribute('src', '/generated/category-tshirt-cutout.png')
    expect(tshirtImage?.parentElement).toHaveClass('rounded-full')
    expect(screen.getByRole('region', { name: 'Đánh giá thực từ cộng đồng' })).toBeInTheDocument()
  })

  it('ProductsPage displays contextual titles, has only one search input on navbar, and allows clearing keyword without resetting filters', async () => {
    global.fetch = vi.fn().mockImplementation(async (url: string) => {
      const urlStr = String(url)
      if (urlStr.includes('/categories')) {
        return { ok: true, status: 200, json: async () => ({ success: true, data: [{ id: 'cat-1', name: 'Áo thun' }] }) }
      }
      if (urlStr.includes('/brands')) {
        return { ok: true, status: 200, json: async () => ({ success: true, data: [] }) }
      }
      if (urlStr.includes('/products')) {
        return {
          ok: true,
          status: 200,
          json: async () => ({
            success: true,
            data: {
              content: [],
              totalElements: 5,
              totalPages: 1,
              page: 0,
              last: true,
            },
          }),
        }
      }
      return { ok: true, status: 200, json: async () => ({ success: true, data: {} }) }
    })

    const { unmount } = render(
      <MemoryRouter initialEntries={['/products?gender=MALE']}>
        <AuthProvider>
          <ProductsPage />
        </AuthProvider>
      </MemoryRouter>
    )
    expect(await screen.findByRole('heading', { level: 1, name: 'Thời trang nam' })).toBeInTheDocument()
    unmount()

    const { unmount: unmountFemale } = render(
      <MemoryRouter initialEntries={['/products?gender=FEMALE']}>
        <AuthProvider>
          <ProductsPage />
        </AuthProvider>
      </MemoryRouter>
    )
    expect(await screen.findByRole('heading', { level: 1, name: 'Thời trang nữ' })).toBeInTheDocument()
    unmountFemale()

    render(
      <MemoryRouter initialEntries={['/products?q=cotton&gender=MALE']}>
        <AuthProvider>
          <ProductsPage />
        </AuthProvider>
      </MemoryRouter>
    )
    expect(await screen.findByText('Kết quả tìm kiếm cho "cotton"')).toBeInTheDocument()
    expect(screen.getByRole('combobox', { name: 'Sắp xếp sản phẩm' })).toHaveValue('relevance')

    // 1. Ensure NO search form inside ProductsPage main content (only 1 searchbox in entire DOM from header)
    const formsWithSearch = screen.queryAllByRole('search')
    expect(formsWithSearch.length).toBe(1) // Only header-search exists

    // 2. Active keyword indicator displays search keyword and count
    expect(screen.getByText(/Từ khóa:/)).toBeInTheDocument()
    expect(await screen.findByText('(5 kết quả)')).toBeInTheDocument()

    // 3. Clear keyword button is present
    const clearBtn = screen.getByTitle('Xóa từ khóa tìm kiếm')
    expect(clearBtn).toBeInTheDocument()
    fireEvent.click(clearBtn)
    expect(screen.getByRole('combobox', { name: 'Sắp xếp sản phẩm' })).toHaveValue('newest')
  })

  it('ProfilePage does NOT contain avatarUrl text input and provides file upload and delete functionality', async () => {
    tokens.set({
      accessToken: createFakeToken(),
      refreshToken: 'valid-refresh',
      tokenType: 'Bearer',
      expiresIn: 3600,
    })

    global.fetch = vi.fn().mockImplementation(async (url: string, init?: RequestInit) => {
      const urlStr = String(url)
      if (urlStr.includes('/v1/users/me/avatar') && init?.method === 'DELETE') {
        return {
          ok: true,
          status: 200,
          json: async () => ({
            success: true,
            data: {
              email: 'test@example.com',
              username: 'testuser',
              fullName: 'Nguyen Test',
              phone: '0901234567',
              avatarUrl: null,
              emailVerified: true,
            },
          }),
        }
      }
      if (urlStr.includes('/v1/users/me')) {
        return {
          ok: true,
          status: 200,
          json: async () => ({
            success: true,
            data: {
              email: 'test@example.com',
              username: 'testuser',
              fullName: 'Nguyen Test',
              phone: '0901234567',
              avatarUrl: 'https://cdn.example.com/existing-avatar.jpg',
              emailVerified: true,
            },
          }),
        }
      }
      return { ok: true, status: 200, json: async () => ({ success: true, data: {} }) }
    })

    render(
      <MemoryRouter initialEntries={['/account/profile']}>
        <AuthProvider>
          <ProfilePage />
        </AuthProvider>
      </MemoryRouter>
    )

    // Verify user info is loaded
    expect(await screen.findByText('Nguyen Test')).toBeInTheDocument()

    // CRITICAL: Ensure URL input field for avatar does NOT exist
    expect(screen.queryByLabelText('URL ảnh đại diện')).not.toBeInTheDocument()
    expect(screen.queryByPlaceholderText('https://...')).not.toBeInTheDocument()

    // Ensure "Thay đổi ảnh" button is present
    expect(screen.getByRole('button', { name: 'Thay đổi ảnh' })).toBeInTheDocument()

    // Ensure "Xóa ảnh đại diện" button is present when avatar exists
    const deleteBtn = screen.getByRole('button', { name: 'Xóa ảnh đại diện' })
    expect(deleteBtn).toBeInTheDocument()

    // Click "Xóa ảnh đại diện" and verify API is called
    fireEvent.click(deleteBtn)
    await waitFor(() => {
      expect(screen.getByText('Đã xóa ảnh đại diện.')).toBeInTheDocument()
    })
  })
})
