import { cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { afterEach, describe, expect, it } from 'vitest'
import { ProductGallery } from '../components/ProductGallery'
import { productImageSource } from '../utils/productImageSource'

const original = 'https://salt.tikicdn.com/cache/280x280/ts/product/aa/black.jpg'
const large = original.replace('280x280', 'w1200')
const photos = [{ id: 'general', imageUrl: 'https://cdn/general.jpg', primary: true, sortOrder: 0 }]
afterEach(cleanup)
describe('Ảnh màu rõ và popup sản phẩm', () => {
  it('upgrades only known small CDN paths, preserving the same asset, query and fragment', () => {
    expect(productImageSource(original + '?v=1#black')).toBe(large + '?v=1#black')
    for (const url of ['https://cdn/280x280/black.jpg', 'https://salt.tikicdn.com.evil.test/cache/280x280/ts/product/a.jpg', 'blob:preview', 'https://res.cloudinary.com/demo/image/upload/v1/black.jpg', original.replace('280x280', 'w2000')]) expect(productImageSource(url)).toBe(url)
  })
  it('uses the high resolution URL in gallery and popup, never the thumbnail stretched to fill', () => {
    render(<ProductGallery images={photos} productName="Áo" selectedImageUrl={original} selectedColor="Đen" />)
    expect(screen.getByAltText('Áo — ảnh 1')).toHaveAttribute('src', large)
    expect(screen.getByAltText('Áo — ảnh 1')).toHaveClass('object-cover', 'aspect-[2/3]')
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Xem ảnh 1' }))
    expect(screen.getByRole('dialog')).toHaveAccessibleName('Ảnh sản phẩm Áo')
    expect(screen.getByAltText('Áo — ảnh phóng to 1')).toHaveAttribute('src', large)
  })
  it('falls back to the original same-color image when high resolution fails and caps low resolution display', () => {
    render(<ProductGallery images={photos} productName="Áo" selectedImageUrl={original} />)
    const image = screen.getByAltText('Áo — ảnh 1')
    fireEvent.error(image)
    expect(image).toHaveAttribute('src', original)
    Object.defineProperties(image, { naturalWidth: { value: 280 }, naturalHeight: { value: 280 } })
    fireEvent.load(image)
    fireEvent.click(screen.getByRole('button', { name: 'Xem ảnh 1' }))
    const enlarged = screen.getByAltText('Áo — ảnh phóng to 1')
    fireEvent.error(enlarged)
    Object.defineProperties(enlarged, { naturalWidth: { value: 280 }, naturalHeight: { value: 280 } })
    fireEvent.load(enlarged)
    expect(enlarged).toHaveStyle({ maxWidth: '280px', maxHeight: '280px' })
    fireEvent.click(screen.getByRole('button', { name: 'Đóng ảnh phóng to' }))
    expect(screen.getByText(/Ảnh màu này có độ phân giải thấp/)).toBeInTheDocument()
    fireEvent.error(image)
    expect(screen.getByAltText('Áo — ảnh 1')).toHaveAttribute('src', photos[0].imageUrl)
  })
  it('supports 1:1 zoom, keyboard navigation, focus trap, Escape and scroll/focus restoration', () => {
    render(<ProductGallery images={photos} productName="Áo" selectedImageUrl={original} />)
    const opener = screen.getByRole('button', { name: 'Xem ảnh 1' })
    opener.focus(); fireEvent.click(opener)
    const dialog = screen.getByRole('dialog'), close = within(dialog).getByRole('button', { name: 'Đóng ảnh phóng to' })
    expect(close).toHaveFocus(); expect(document.body.style.overflow).toBe('hidden')
    fireEvent.click(within(dialog).getByRole('button', { name: 'Phóng to 1:1' }))
    expect(within(dialog).getByRole('button', { name: 'Vừa màn hình' })).toHaveAttribute('aria-pressed', 'true')
    fireEvent.keyDown(dialog, { key: 'ArrowRight' })
    expect(screen.getByAltText('Áo — ảnh phóng to 2')).toHaveAttribute('src', photos[0].imageUrl)
    expect(within(dialog).getByRole('button', { name: 'Phóng to 1:1' })).toHaveAttribute('aria-pressed', 'false')
    const first = within(dialog).getByRole('button', { name: 'Phóng to 1:1' }), last = within(dialog).getByRole('button', { name: 'Ảnh trước' })
    first.focus(); fireEvent.keyDown(first, { key: 'Tab', shiftKey: true }); expect(last).toHaveFocus()
    fireEvent.keyDown(last, { key: 'Tab' }); expect(first).toHaveFocus()
    fireEvent.keyDown(dialog, { key: 'Escape' })
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument(); expect(opener).toHaveFocus(); expect(document.body.style.overflow).toBe('')
  })
  it('keeps color selection separate from opening the popup and resets the photo on color change', () => {
    const { rerender } = render(<ProductGallery images={photos} productName="Áo" selectedImageUrl={original} selectedColor="Đen" />)
    rerender(<ProductGallery images={photos} productName="Áo" selectedImageUrl="https://cdn/white.jpg" selectedColor="Trắng" />)
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Xem ảnh 1' }))
    expect(screen.getByAltText('Áo — ảnh phóng to 1')).toHaveAttribute('src', 'https://cdn/white.jpg')
  })
})
