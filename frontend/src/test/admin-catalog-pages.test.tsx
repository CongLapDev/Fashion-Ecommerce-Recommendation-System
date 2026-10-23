import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { adminCatalogApi } from '../api/catalog'
import { AdminProductCreatePage } from '../pages/AdminProductCreatePage'
import { AdminProductEditPage } from '../pages/AdminProductEditPage'
import { AdminCatalogPage } from '../pages/AdminCatalogPage'
import { ProductImagesEditor } from '../components/catalog/ProductImagesEditor'
import type { Product } from '../types/catalog'

vi.mock('../api/catalog', () => ({ adminCatalogApi: { products: vi.fn(), product: vi.fn(), categories: vi.fn(), brands: vi.fn(), tags: vi.fn(), saveProduct: vi.fn(), saveVariant: vi.fn(), deleteVariant: vi.fn(), activateVariant: vi.fn(), uploadImage: vi.fn(), updateImage: vi.fn(), deleteImage: vi.fn() } }))
const category = { id: 'c', name: 'Áo', slug: 'ao', active: true, sortOrder: 0 }
const brand = { id: 'b', name: 'HCL', slug: 'hcl', active: true }
const draft: Product = { id: 'p', name: 'Áo mẫu', slug: 'ao-mau', category, brand, basePrice: 100000, status: 'DRAFT', tags: [], images: [], variants: [], createdAt: '', totalSold: 0, avgRating: 0, reviewCount: 0 }
const ready: Product = { ...draft, images: [{ id: 'i', imageUrl: 'https://cdn/image.jpg', primary: true, sortOrder: 0 }], variants: [{ id: 'v', sku: 'SKU-1', price: 100000, active: true }] }
afterEach(() => { cleanup(); vi.unstubAllGlobals(); vi.restoreAllMocks() })
beforeEach(() => {
  vi.resetAllMocks(); vi.stubGlobal('confirm', vi.fn().mockReturnValue(true))
  vi.mocked(adminCatalogApi.categories).mockResolvedValue([category]); vi.mocked(adminCatalogApi.brands).mockResolvedValue([brand]); vi.mocked(adminCatalogApi.tags).mockResolvedValue([])
  vi.mocked(adminCatalogApi.product).mockResolvedValue(draft)
})
function editor() { return render(<MemoryRouter initialEntries={['/admin/catalog/products/p/edit']}><Routes><Route path="/admin/catalog/products/:id/edit" element={<AdminProductEditPage />} /><Route path="/admin/catalog" element={<p>Danh sách đích</p>} /></Routes></MemoryRouter>) }
describe('Bốn màn hình Catalog', () => {
  it('creates only DRAFT and redirects to its edit screen after automatic slug', async () => {
    vi.mocked(adminCatalogApi.saveProduct).mockResolvedValue(draft)
    render(<MemoryRouter initialEntries={['/new']}><Routes><Route path="/new" element={<AdminProductCreatePage />} /><Route path="/admin/catalog/products/:id/edit" element={<p>Chỉnh sửa bản nháp</p>} /></Routes></MemoryRouter>)
    await waitFor(() => expect(screen.getByLabelText('Tên sản phẩm *')).not.toBeDisabled())
    fireEvent.change(screen.getByLabelText('Tên sản phẩm *'), { target: { value: 'Áo sơ mi đẹp' } }); fireEvent.blur(screen.getByLabelText('Tên sản phẩm *'))
    expect(screen.getByLabelText('Slug *')).toHaveValue('ao-so-mi-dep')
    fireEvent.change(screen.getByLabelText('Danh mục *'), { target: { value: 'c' } }); fireEvent.change(screen.getByLabelText('Thương hiệu *'), { target: { value: 'b' } })
    fireEvent.change(screen.getByLabelText('Giá gốc *'), { target: { value: '100000' } })
    fireEvent.submit(screen.getByRole('button', { name: 'Lưu và tiếp tục →' }).closest('form')!)
    await screen.findByText('Chỉnh sửa bản nháp')
    expect(adminCatalogApi.saveProduct).toHaveBeenCalledWith(expect.objectContaining({ name: 'Áo sơ mi đẹp', status: 'DRAFT', basePrice: 100000, slug: 'ao-so-mi-dep' }))
    expect(confirm).not.toHaveBeenCalled()
  })
  it('fetches detail directly, displays inactive SKU and locks ACTIVE without assets', async () => {
    vi.mocked(adminCatalogApi.product).mockResolvedValue({ ...draft, variants: [{ id: 'v', sku: 'OLD-SKU', price: 100, active: false }] })
    editor(); await screen.findByText('OLD-SKU')
    expect(adminCatalogApi.product).toHaveBeenCalledWith('p')
    expect(screen.getByRole('option', { name: 'Đang bán' })).toBeDisabled()
    expect(screen.getByText(/Tồn kho mặc định là 0/)).toBeInTheDocument()
  })
  it('publishes only after primary image and active variant exist', async () => {
    vi.mocked(adminCatalogApi.product).mockResolvedValue(ready)
    vi.mocked(adminCatalogApi.saveProduct).mockResolvedValue({ ...ready, status: 'ACTIVE' })
    editor(); await screen.findByText('SKU-1')
    fireEvent.change(screen.getByLabelText('Trạng thái sản phẩm'), { target: { value: 'ACTIVE' } })
    fireEvent.submit(document.getElementById('catalog-product-edit')!)
    await waitFor(() => expect(adminCatalogApi.saveProduct).toHaveBeenCalledWith(expect.objectContaining({ status: 'ACTIVE' }), 'p'))
    await screen.findByText('Đã lưu thay đổi sản phẩm.')
    expect(screen.queryByText('Có thay đổi chưa lưu')).not.toBeInTheDocument()
  })
  it('allows basic changes to legacy ACTIVE without assets and warns about missing assets', async () => {
    vi.mocked(adminCatalogApi.product).mockResolvedValue({ ...draft, status: 'ACTIVE' })
    vi.mocked(adminCatalogApi.saveProduct).mockResolvedValue({ ...draft, status: 'ACTIVE', name: 'Tên mới' })
    editor(); await screen.findByLabelText('Tên sản phẩm *')
    expect(screen.getByText(/Sản phẩm đang bán nhưng thiếu/)).toBeInTheDocument()
    fireEvent.change(screen.getByLabelText('Tên sản phẩm *'), { target: { value: 'Tên mới' } })
    fireEvent.submit(document.getElementById('catalog-product-edit')!)
    await waitFor(() => expect(adminCatalogApi.saveProduct).toHaveBeenCalledWith(expect.objectContaining({ status: 'ACTIVE', name: 'Tên mới' }), 'p'))
  })
  it('preserves dirty basic form while adding SKU, then enables publication', async () => {
    const withImage = { ...draft, images: ready.images }
    vi.mocked(adminCatalogApi.product).mockResolvedValueOnce(withImage).mockResolvedValue(ready)
    vi.mocked(adminCatalogApi.saveVariant).mockResolvedValue(ready.variants[0])
    editor(); await screen.findByLabelText('Tên sản phẩm *')
    fireEvent.change(screen.getByLabelText('Tên sản phẩm *'), { target: { value: 'Chưa lưu' } })
    fireEvent.change(screen.getByLabelText('Mã SKU *'), { target: { value: 'SKU-1' } }); fireEvent.change(screen.getByLabelText('Giá bán *'), { target: { value: '100000' } })
    fireEvent.submit(screen.getByRole('button', { name: 'Thêm biến thể' }).closest('form')!)
    await screen.findByText('Đã thêm biến thể.')
    expect(screen.getByLabelText('Tên sản phẩm *')).toHaveValue('Chưa lưu')
    expect(screen.getByRole('option', { name: 'Đang bán' })).not.toBeDisabled()
    expect(adminCatalogApi.saveVariant).toHaveBeenCalledWith('p', expect.not.objectContaining({ quantity: expect.anything() }))
  })
  it('blocks navigation when user refuses unsaved-change confirmation', async () => {
    vi.mocked(confirm).mockReturnValue(false)
    editor(); await screen.findByLabelText('Tên sản phẩm *')
    fireEvent.change(screen.getByLabelText('Tên sản phẩm *'), { target: { value: 'Chưa lưu' } })
    fireEvent.click(screen.getByRole('link', { name: '← Quay lại danh sách' }))
    expect(confirm).toHaveBeenCalled(); expect(screen.queryByText('Danh sách đích')).not.toBeInTheDocument()
    vi.mocked(confirm).mockReturnValue(true); fireEvent.click(screen.getByRole('link', { name: '← Quay lại danh sách' }))
    await screen.findByText('Danh sách đích')
  })
  it('renders pagination and routes edit independently from list state', async () => {
    vi.mocked(adminCatalogApi.products).mockResolvedValue({ content: [draft], page: 0, size: 20, totalElements: 21, totalPages: 2, last: false })
    render(<MemoryRouter><AdminCatalogPage /></MemoryRouter>); await screen.findByText('Áo mẫu')
    expect(screen.getByRole('link', { name: 'Sửa' })).toHaveAttribute('href', '/admin/catalog/products/p/edit')
    fireEvent.click(screen.getByRole('button', { name: 'Trang sau' }))
    await waitFor(() => expect(adminCatalogApi.products).toHaveBeenLastCalledWith(1, 20))
  })
  it('shows translated duplicate slug error beside the field', async () => {
    vi.mocked(adminCatalogApi.saveProduct).mockRejectedValue({ code: 'PRODUCT_SLUG_EXISTS', message: 'SQL failure' })
    editor(); await screen.findByLabelText('Tên sản phẩm *')
    fireEvent.submit(document.getElementById('catalog-product-edit')!)
    const alert = await screen.findByRole('alert')
    expect(alert.closest('label')).toHaveTextContent('Slug *'); expect(alert).toHaveTextContent('Đường dẫn sản phẩm đã tồn tại')
    expect(screen.queryByText('SQL failure')).not.toBeInTheDocument()
  })
  it('previews upload, makes first image primary, and revokes object URL', async () => {
    const create = vi.spyOn(URL, 'createObjectURL').mockReturnValue('blob:preview'), revoke = vi.spyOn(URL, 'revokeObjectURL').mockImplementation(() => {})
    vi.mocked(adminCatalogApi.uploadImage).mockResolvedValue(ready.images[0])
    const reload = vi.fn().mockResolvedValue(undefined)
    render(<ProductImagesEditor product={draft} reload={reload} onBusy={vi.fn()} />)
    const file = new File(['image'], 'shirt.png', { type: 'image/png' })
    fireEvent.change(screen.getByLabelText('Chọn ảnh'), { target: { files: [file] } })
    expect(screen.getByRole('img', { name: 'Ảnh xem trước khi tải' })).toHaveAttribute('src', 'blob:preview')
    fireEvent.click(screen.getByRole('button', { name: 'Tải lên' }))
    await screen.findByText('Đã tải ảnh sản phẩm.')
    expect(adminCatalogApi.uploadImage).toHaveBeenCalledWith('p', file, 0, true)
    expect(create).toHaveBeenCalledWith(file); expect(revoke).toHaveBeenCalledWith('blob:preview')
  })
  it('confirms image deletion and keeps image errors within section', async () => {
    vi.mocked(adminCatalogApi.deleteImage).mockRejectedValue({ code: 'CLOUDINARY_DELETE_FAILED' })
    render(<ProductImagesEditor product={ready} reload={vi.fn()} onBusy={vi.fn()} />)
    vi.mocked(confirm).mockReturnValue(false); fireEvent.click(screen.getByRole('button', { name: 'Xóa ảnh' })); expect(adminCatalogApi.deleteImage).not.toHaveBeenCalled()
    vi.mocked(confirm).mockReturnValue(true); fireEvent.click(screen.getByRole('button', { name: 'Xóa ảnh' }))
    expect(await within(document.getElementById('images')!).findByRole('alert')).toHaveTextContent('Xóa ảnh thất bại')
  })
})
