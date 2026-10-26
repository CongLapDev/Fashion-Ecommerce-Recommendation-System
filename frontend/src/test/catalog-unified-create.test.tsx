import { act, cleanup, fireEvent, render, renderHook, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { MemoryRouter } from 'react-router-dom'
import { adminCatalogApi } from '../api/catalog'
import { useProductCreation, type DraftPhoto, type DraftVariant } from '../hooks/useProductCreation'
import { emptyProduct } from '../components/catalog/productFormModel'
import { ColorImageManager } from '../components/catalog/ColorImageManager'
import { ProductImagesEditor } from '../components/catalog/ProductImagesEditor'
import { AdminProductCreatePage } from '../pages/AdminProductCreatePage'
import { variantPayload } from '../components/catalog/variantImageHelpers'
import type { Product, Variant } from '../types/catalog'

vi.mock('../api/catalog', () => ({ adminCatalogApi: { saveProduct: vi.fn(), uploadImage: vi.fn(), product: vi.fn(), updateImage: vi.fn(), saveVariant: vi.fn(), deleteImage: vi.fn(), categories: vi.fn(), brands: vi.fn(), tags: vi.fn() } }))
const product: Product = { id: 'abcdef12-0000-4000-8000-000000000000', name: 'Áo sơ mi', slug: 'ao-so-mi', basePrice: 100000, status: 'DRAFT', category: { id: 'c', name: 'Áo', slug: 'ao', active: true, sortOrder: 0 }, brand: { id: 'b', name: 'HCL', slug: 'hcl', active: true }, images: [], variants: [], tags: [], createdAt: '', avgRating: 0, reviewCount: 0, totalSold: 0 }
const value = { ...emptyProduct, name: 'Áo sơ mi', slug: 'ao-so-mi', categoryId: 'c', brandId: 'b', basePrice: '100000' }
const photo = (key: string, primary = false): DraftPhoto => ({ key, file: new File(['test'], key + '.png', { type: 'image/png' }), previewUrl: 'blob:' + key, primary })
const sku = (key: string, size: string, automaticSku = true): DraftVariant => ({ key, automaticSku, value: { sku: 'MANUAL-' + key, color: 'Đen', colorHex: '#000000', size, price: 100000, originalPrice: null, imageUrl: 'blob:first', active: true } })
beforeEach(() => {
  vi.resetAllMocks(); vi.stubGlobal('confirm', vi.fn().mockReturnValue(true))
  vi.mocked(adminCatalogApi.saveProduct).mockImplementation(async (payload) => ({ ...product, status: (payload as { status: Product['status'] }).status }))
  vi.mocked(adminCatalogApi.uploadImage).mockImplementation(async (_id, file, order, primary) => ({ id: file.name, imageUrl: 'https://cdn/' + file.name, sortOrder: order, primary }))
  vi.mocked(adminCatalogApi.saveVariant).mockImplementation(async (_id, payload, id) => ({ ...payload, id: id ?? 'v-' + (payload as { sku: string }).sku } as Variant))
  vi.mocked(adminCatalogApi.categories).mockResolvedValue([product.category]); vi.mocked(adminCatalogApi.brands).mockResolvedValue([product.brand]); vi.mocked(adminCatalogApi.tags).mockResolvedValue([])
  vi.mocked(adminCatalogApi.product).mockResolvedValue({ ...product, images: [{ id: 'i', imageUrl: 'https://cdn/first.png', primary: true, sortOrder: 0 }], variants: [{ id: 'v', sku: 'SAVED', color: 'Đen', size: 'M', price: 100000, active: true }] })
})
afterEach(() => { cleanup(); vi.restoreAllMocks(); vi.unstubAllGlobals() })
describe('Lưu sản phẩm trên một trang', () => {
  it('creates DRAFT, uploads images, resolves preview URLs, saves SKU, then publishes last', async () => {
    const { result } = renderHook(useProductCreation)
    await act(async () => { await result.current.save(value, [photo('first', true)], [sku('one', 'M'), sku('two', 'L', false)], 'ACTIVE') })
    expect(adminCatalogApi.saveProduct).toHaveBeenNthCalledWith(1, expect.objectContaining({ status: 'DRAFT' }), undefined)
    expect(adminCatalogApi.saveVariant).toHaveBeenNthCalledWith(1, product.id, expect.objectContaining({ sku: 'AO-SO-MI-ABCDEF-DEN-M', imageUrl: 'https://cdn/first.png' }), undefined)
    expect(adminCatalogApi.saveVariant).toHaveBeenNthCalledWith(2, product.id, expect.objectContaining({ sku: 'MANUAL-two', imageUrl: 'https://cdn/first.png' }), undefined)
    expect(adminCatalogApi.saveProduct).toHaveBeenLastCalledWith(expect.objectContaining({ status: 'ACTIVE' }), product.id)
    expect(vi.mocked(adminCatalogApi.saveVariant).mock.invocationCallOrder[1]).toBeLessThan(vi.mocked(adminCatalogApi.saveProduct).mock.invocationCallOrder[1])
    expect(result.current.completed?.status).toBe('ACTIVE')
  })
  it('retries failed image without creating another product or uploading acknowledged images again', async () => {
    vi.mocked(adminCatalogApi.uploadImage).mockResolvedValueOnce({ id: 'first', imageUrl: 'https://cdn/first.png', primary: true, sortOrder: 0 }).mockRejectedValueOnce({ code: 'CLOUDINARY_UPLOAD_FAILED' }).mockResolvedValueOnce({ id: 'second', imageUrl: 'https://cdn/second.png', primary: false, sortOrder: 1 })
    const { result } = renderHook(useProductCreation)
    const photos = [photo('first', true), photo('second')], variants = [sku('one', 'M')]
    await act(async () => { await result.current.save(value, photos, variants, 'ACTIVE') })
    expect(result.current.errors.images).toContain('Tải ảnh lên thất bại')
    expect(adminCatalogApi.saveVariant).not.toHaveBeenCalled()
    expect(result.current.completed).toBeNull()
    await act(async () => { await result.current.save(value, photos, variants, 'ACTIVE') })
    expect(adminCatalogApi.saveProduct).toHaveBeenNthCalledWith(2, expect.objectContaining({ status: 'DRAFT' }), product.id)
    expect(adminCatalogApi.uploadImage).toHaveBeenCalledTimes(3)
    expect(vi.mocked(adminCatalogApi.uploadImage).mock.calls.filter(call => call[1].name === 'first.png')).toHaveLength(1)
    expect(result.current.completed?.status).toBe('ACTIVE')
  })
  it('retries failed SKU and publication without creating already acknowledged SKUs again', async () => {
    const save = vi.mocked(adminCatalogApi.saveVariant)
    save.mockResolvedValueOnce({ ...sku('one', 'M').value, id: 'v1', sku: 'AO-SO-MI-ABCDEF-DEN-M' } as Variant).mockRejectedValueOnce({ code: 'VARIANT_SKU_EXISTS' }).mockResolvedValueOnce({ ...sku('two', 'L').value, id: 'v2', sku: 'MANUAL-two' } as Variant)
    const { result } = renderHook(useProductCreation)
    const photos = [photo('first', true)], variants = [sku('one', 'M'), sku('two', 'L', false)]
    await act(async () => { await result.current.save(value, photos, variants, 'ACTIVE') })
    expect(result.current.errors.variants).toContain('Mã SKU đã tồn tại')
    expect(adminCatalogApi.saveProduct).toHaveBeenCalledTimes(1)
    vi.mocked(adminCatalogApi.saveProduct).mockResolvedValueOnce(product).mockRejectedValueOnce({ code: 'NETWORK_UNAVAILABLE' })
    await act(async () => { await result.current.save(value, photos, variants, 'ACTIVE') })
    expect(result.current.errors.publishing).toBeTruthy()
    await act(async () => { await result.current.save(value, photos, variants, 'ACTIVE') })
    expect(save).toHaveBeenCalledTimes(3)
    expect(adminCatalogApi.uploadImage).toHaveBeenCalledTimes(1)
    expect(result.current.completed?.status).toBe('ACTIVE')
  })
  it('does not publish if backend readback lacks primary image or active SKU', async () => {
    vi.mocked(adminCatalogApi.product).mockResolvedValue(product)
    const { result } = renderHook(useProductCreation)
    await act(async () => { await result.current.save(value, [], [], 'ACTIVE') })
    expect(result.current.errors.publishing).toContain('Chưa đủ ảnh chính')
    expect(adminCatalogApi.saveProduct).toHaveBeenCalledTimes(1)
    expect(result.current.completed).toBeNull()
  })
  it('reconciles a SKU with an acknowledged payload on the same product after a lost response', async () => {
    const payload = { ...sku('one', 'M').value, sku: 'AO-SO-MI-ABCDEF-DEN-M', imageUrl: 'https://cdn/first.png' }
    vi.mocked(adminCatalogApi.product).mockResolvedValue({ ...product, images: [{ id: 'i', imageUrl: payload.imageUrl, primary: true, sortOrder: 0 }], variants: [{ ...payload, id: 'already-saved' } as Variant] })
    const { result } = renderHook(useProductCreation)
    await act(async () => { await result.current.save(value, [photo('first', true)], [sku('one', 'M')], 'ACTIVE') })
    expect(adminCatalogApi.saveVariant).not.toHaveBeenCalled()
    expect(result.current.savedVariants.get('one')?.variant.id).toBe('already-saved')
  })
  it('stages common color images locally and protects referenced photos before saving', async () => {
    vi.spyOn(URL, 'createObjectURL').mockReturnValueOnce('blob:first').mockReturnValueOnce('blob:second')
    vi.spyOn(URL, 'revokeObjectURL').mockImplementation(() => {})
    render(<MemoryRouter><AdminProductCreatePage /></MemoryRouter>)
    await waitFor(() => expect(screen.getByLabelText('Tên sản phẩm *')).not.toBeDisabled())
    fireEvent.change(screen.getByLabelText('Chọn ảnh sản phẩm'), { target: { files: [photo('first').file, photo('second').file] } })
    fireEvent.click(screen.getByRole('button', { name: '+ Thêm màu' }))
    expect(screen.queryByText('Thiết lập màu dự phòng (không bắt buộc)')).not.toBeInTheDocument()
    expect(screen.queryByLabelText('Mã màu HEX')).not.toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Chọn ảnh 1 (ảnh chính)' }))
    fireEvent.click(screen.getByRole('button', { name: 'Đen' }))
    fireEvent.click(screen.getByRole('button', { name: 'Áp dụng màu' }))
    fireEvent.click(screen.getAllByRole('button', { name: 'Bỏ ảnh' })[0])
    expect(screen.getByRole('alert')).toHaveTextContent('Ảnh đang được gán cho màu chưa có biến thể')
    fireEvent.click(screen.getByRole('button', { name: 'M' }))
    fireEvent.change(screen.getByLabelText('Giá bán *'), { target: { value: '100000' } })
    fireEvent.submit(screen.getByRole('button', { name: 'Thêm biến thể' }).closest('form')!)
    await screen.findByText('Đã thêm biến thể vào danh sách, chưa lưu lên hệ thống.')
    fireEvent.click(screen.getByRole('button', { name: 'L' }))
    fireEvent.submit(screen.getByRole('button', { name: 'Thêm biến thể' }).closest('form')!)
    await waitFor(() => expect(document.querySelectorAll('#variants tbody tr')).toHaveLength(2))
    fireEvent.click(screen.getByRole('button', { name: 'Đổi ảnh / sửa màu Đen' }))
    fireEvent.click(screen.getByRole('button', { name: 'Chọn ảnh 2' }))
    fireEvent.click(screen.getByRole('button', { name: 'Áp dụng màu' }))
    await waitFor(() => expect([...document.querySelectorAll('#variants tbody img')].every(image => image.getAttribute('src') === 'blob:second')).toBe(true))
    fireEvent.click(screen.getAllByRole('button', { name: 'Bỏ ảnh' })[1])
    expect(screen.getByRole('alert')).toHaveTextContent('Ảnh đang được gán cho biến thể')
    expect(adminCatalogApi.saveProduct).not.toHaveBeenCalled(); expect(adminCatalogApi.saveVariant).not.toHaveBeenCalled(); expect(adminCatalogApi.uploadImage).not.toHaveBeenCalled()
  })
  it('keeps staged files local until Save and revokes previews on removal and unmount', async () => {
    const create = vi.spyOn(URL, 'createObjectURL').mockReturnValueOnce('blob:one').mockReturnValueOnce('blob:two')
    const revoke = vi.spyOn(URL, 'revokeObjectURL').mockImplementation(() => {})
    const { unmount } = render(<MemoryRouter><AdminProductCreatePage /></MemoryRouter>)
    await waitFor(() => expect(screen.getByLabelText('Tên sản phẩm *')).not.toBeDisabled())
    fireEvent.change(screen.getByLabelText('Chọn ảnh sản phẩm'), { target: { files: [photo('one').file, photo('two').file] } })
    expect(create).toHaveBeenCalledTimes(2)
    expect(adminCatalogApi.saveProduct).not.toHaveBeenCalled(); expect(adminCatalogApi.uploadImage).not.toHaveBeenCalled()
    fireEvent.click(screen.getAllByRole('button', { name: 'Bỏ ảnh' })[0])
    expect(revoke).toHaveBeenCalledWith('blob:one'); unmount()
    expect(revoke).toHaveBeenCalledWith('blob:two')
  })
  it('protects navigation and gallery deletion for a prepared color without any SKU', async () => {
    vi.mocked(adminCatalogApi.product).mockResolvedValue({ ...product, images: [{ id: 'i', imageUrl: 'https://cdn/first.png', primary: true, sortOrder: 0 }] })
    const { AdminProductEditPage } = await import('../pages/AdminProductEditPage')
    const { Routes, Route } = await import('react-router-dom')
    render(<MemoryRouter initialEntries={['/admin/catalog/products/p/edit']}><Routes><Route path="/admin/catalog/products/:id/edit" element={<AdminProductEditPage />} /><Route path="/admin/catalog" element={<p>Đã rời trang</p>} /></Routes></MemoryRouter>)
    await screen.findByRole('button', { name: '+ Thêm màu' })
    fireEvent.click(screen.getByRole('button', { name: '+ Thêm màu' }))
    fireEvent.click(screen.getByRole('button', { name: 'Chọn ảnh 1 (ảnh chính)' }))
    fireEvent.click(screen.getByRole('button', { name: 'Đen' }))
    fireEvent.click(screen.getByRole('button', { name: 'Áp dụng màu' }))
    fireEvent.click(screen.getByRole('button', { name: 'Xóa ảnh' }))
    expect(screen.getByRole('alert')).toHaveTextContent('Ảnh đang được dùng cho màu chưa có biến thể')
    expect(adminCatalogApi.deleteImage).not.toHaveBeenCalled()
    vi.mocked(confirm).mockReturnValue(false)
    fireEvent.click(screen.getByRole('link', { name: '← Quay lại danh sách' }))
    expect(confirm).toHaveBeenCalled()
    expect(screen.queryByText('Đã rời trang')).not.toBeInTheDocument()
  })
})
describe('Ảnh đại diện chung theo màu', () => {
  const blackM: Variant = { id: 'm', sku: 'BLACK-M', color: 'Đen', size: 'M', price: 100000, active: true, imageUrl: 'https://legacy/black.jpg' }
  const blackL: Variant = { ...blackM, id: 'l', sku: 'BLACK-L', size: 'L', active: false, imageUrl: 'https://legacy/other.jpg' }
  const image = { id: 'photo', imageUrl: 'https://cdn/black.jpg', primary: true, sortOrder: 0 }
  it('applies selected image to active and inactive SKU while preserving all other fields', async () => {
    render(<ColorImageManager product={{ ...product, images: [image], variants: [blackM, blackL] }} reload={vi.fn()} onBusy={vi.fn()} />)
    expect(screen.getByText('Đang có nhiều ảnh khác nhau giữa các size.')).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Đổi ảnh / sửa màu Đen' }))
    fireEvent.click(screen.getByRole('button', { name: 'Chọn ảnh 1 (ảnh chính)' }))
    fireEvent.click(screen.getByRole('button', { name: 'Áp dụng màu' }))
    await screen.findByText('Đã áp dụng ảnh màu Đen cho 2 biến thể, gồm cả biến thể tạm ẩn.')
    expect(adminCatalogApi.saveVariant).toHaveBeenCalledWith(product.id, variantPayload(blackM, image.imageUrl), 'm')
    expect(adminCatalogApi.saveVariant).toHaveBeenCalledWith(product.id, variantPayload(blackL, image.imageUrl), 'l')
  })
  it('reports partial color-image failure and reloads actual state for retry', async () => {
    vi.mocked(adminCatalogApi.saveVariant).mockResolvedValueOnce(blackM).mockRejectedValueOnce({ code: 'NETWORK_UNAVAILABLE' })
    const reload = vi.fn().mockResolvedValue(undefined)
    render(<ColorImageManager product={{ ...product, images: [image], variants: [blackM, blackL] }} reload={reload} onBusy={vi.fn()} />)
    fireEvent.click(screen.getByRole('button', { name: 'Đổi ảnh / sửa màu Đen' }))
    fireEvent.click(screen.getByRole('button', { name: 'Chọn ảnh 1 (ảnh chính)' }))
    fireEvent.click(screen.getByRole('button', { name: 'Áp dụng màu' }))
    await waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent('Đã xử lý 1/2 biến thể'))
    expect(reload).toHaveBeenCalled()
  })
  it('blocks deletion of a gallery image referenced by any SKU, including inactive', () => {
    render(<ProductImagesEditor product={{ ...product, images: [image], variants: [{ ...blackL, imageUrl: image.imageUrl }] }} reload={vi.fn()} onBusy={vi.fn()} />)
    fireEvent.click(screen.getByRole('button', { name: 'Xóa ảnh' }))
    expect(screen.getByRole('alert')).toHaveTextContent('Ảnh đang được dùng làm đại diện biến thể')
    expect(adminCatalogApi.deleteImage).not.toHaveBeenCalled(); expect(confirm).not.toHaveBeenCalled()
  })
})
