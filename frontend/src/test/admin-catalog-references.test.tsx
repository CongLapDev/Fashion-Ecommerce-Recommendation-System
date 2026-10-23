import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ReferenceManager } from '../components/catalog/ReferenceManager'
import type { Category } from '../types/catalog'

afterEach(() => { cleanup(); vi.unstubAllGlobals() })
const parent: Category = { id: 'parent', name: 'Áo', slug: 'ao', sortOrder: 1, active: true }
const child: Category = { id: 'child', name: 'Áo khoác', slug: 'ao-khoac', description: 'Mô tả', imageUrl: 'https://cdn/image.jpg', sortOrder: 17, active: false, parentId: 'parent' }
describe('Tham chiếu Catalog', () => {
  it('prefills and preserves all category fields on update', async () => {
    const save = vi.fn().mockResolvedValue(child), reload = vi.fn().mockResolvedValue(undefined)
    render(<ReferenceManager title="Danh mục" items={[child]} categories={[parent, child]} save={save} remove={vi.fn()} reload={reload} />)
    fireEvent.click(screen.getByRole('button', { name: 'Sửa' }))
    expect(screen.getByLabelText('Thứ tự')).toHaveValue(17)
    expect(screen.getByLabelText('Danh mục cha')).toHaveValue('parent')
    expect(screen.getByLabelText('Đang hoạt động')).not.toBeChecked()
    expect(screen.getByRole('img')).toHaveAttribute('src', child.imageUrl)
    fireEvent.change(screen.getByLabelText('Tên *'), { target: { value: 'Áo khoác mới' } })
    fireEvent.click(screen.getByRole('button', { name: 'Cập nhật' }))
    await waitFor(() => expect(save).toHaveBeenCalledWith({ name: 'Áo khoác mới', slug: 'ao-khoac', description: 'Mô tả', imageUrl: child.imageUrl, sortOrder: 17, active: false, parentId: 'parent' }, 'child'))
  })
  it('preserves inactive brand and existing logo even though logo is not editable', async () => {
    const save = vi.fn().mockResolvedValue({})
    render(<ReferenceManager title="Thương hiệu" items={[{ id: 'brand', name: 'HCL', slug: 'hcl', active: false, description: 'Thương hiệu Việt', logoUrl: 'https://cdn/logo.png' }]} save={save} remove={vi.fn()} reload={async () => {}} />)
    fireEvent.click(screen.getByRole('button', { name: 'Sửa' }))
    fireEvent.click(screen.getByRole('button', { name: 'Cập nhật' }))
    await waitFor(() => expect(save).toHaveBeenCalledWith({ name: 'HCL', slug: 'hcl', description: 'Thương hiệu Việt', logoUrl: 'https://cdn/logo.png', active: false }, 'brand'))
  })
  it('requires confirmation before delete and translates server errors', async () => {
    const remove = vi.fn().mockRejectedValue({ code: 'DUPLICATE_KEY', message: 'SQL failed' })
    const confirm = vi.fn().mockReturnValue(false)
    vi.stubGlobal('confirm', confirm)
    render(<ReferenceManager title="Tag" items={[{ id: 't', name: 'Hè', slug: 'he' }]} save={vi.fn()} remove={remove} reload={async () => {}} />)
    fireEvent.click(screen.getByRole('button', { name: 'Xóa' })); expect(remove).not.toHaveBeenCalled()
    confirm.mockReturnValue(true); fireEvent.click(screen.getByRole('button', { name: 'Xóa' }))
    await waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent('Dữ liệu đã tồn tại'))
    expect(screen.queryByText('SQL failed')).not.toBeInTheDocument()
  })
  it('auto-slugs new names while preserving a manually edited slug', () => {
    render(<ReferenceManager title="Tag" items={[]} save={vi.fn()} remove={vi.fn()} reload={async () => {}} />)
    fireEvent.click(screen.getByRole('button', { name: '+ Thêm mới' }))
    fireEvent.change(screen.getByLabelText('Tên *'), { target: { value: 'Đồ mùa hè' } })
    expect(screen.getByLabelText('Slug *')).toHaveValue('do-mua-he')
    fireEvent.change(screen.getByLabelText('Slug *'), { target: { value: 'tag-tuy-chinh' } })
    fireEvent.change(screen.getByLabelText('Tên *'), { target: { value: 'Mùa đông' } })
    expect(screen.getByLabelText('Slug *')).toHaveValue('tag-tuy-chinh')
  })
  it('edits tags with only name/slug and keeps duplicate error inside drawer', async () => {
    const save = vi.fn().mockRejectedValue({ code: 'TAG_SLUG_EXISTS', message: 'duplicate tag' })
    render(<ReferenceManager title="Tag" items={[{ id: 't', name: 'Hè', slug: 'he' }]} save={save} remove={vi.fn()} reload={async () => {}} />)
    fireEvent.click(screen.getByRole('button', { name: 'Sửa' }))
    expect(screen.getByLabelText('Tên *')).toHaveValue('Hè')
    fireEvent.click(screen.getByRole('button', { name: 'Cập nhật' }))
    await waitFor(() => expect(save).toHaveBeenCalledWith({ name: 'Hè', slug: 'he' }, 't'))
    const alert = await screen.findByRole('alert')
    expect(alert.closest('[role="dialog"]')).toBeInTheDocument()
    expect(alert.closest('label')).toHaveTextContent('Slug *')
    expect(alert).toHaveTextContent('Đường dẫn tag đã tồn tại')
    fireEvent.keyDown(document, { key: 'Escape' })
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  })
})
