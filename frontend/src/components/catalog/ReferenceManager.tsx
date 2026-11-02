import { useState, type FormEvent } from 'react'
import type { Brand, Category, Tag } from '../../types/catalog'
import { CatalogDrawer } from './CatalogDrawer'
import { button, catalogError, catalogErrorField, input, secondary, slugify } from './catalogForm'

type Reference = Category | Brand | Tag
export function ReferenceManager({ title, items, save, remove, reload, categories = [] }: {
  title: string; items: Reference[]; categories?: Category[]
  save: (value: object, id?: string) => Promise<unknown>
  remove: (id: string) => Promise<unknown>; reload: () => Promise<void>
}) {
  const [open, setOpen] = useState(false)
  const [edit, setEdit] = useState<Reference | null>(null)
  const [error, setError] = useState('')
  const [errorField, setErrorField] = useState<string>()
  const [busy, setBusy] = useState(false)
  const [imageUrl, setImageUrl] = useState('')
  const category = title === 'Danh mục', brand = title === 'Thương hiệu'
  function select(item: Reference | null) {
    setOpen(true); setEdit(item); setError(''); setErrorField(undefined)
    setImageUrl(item && 'imageUrl' in item ? item.imageUrl ?? '' : '')
  }
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = event.currentTarget, fields = new FormData(form)
    const value = { name: fields.get('name'), slug: fields.get('slug'),
      ...(category || brand ? { description: fields.get('description'), active: fields.get('active') === 'on' } : {}),
      ...(category ? { imageUrl: fields.get('imageUrl'), sortOrder: Number(fields.get('sortOrder')), parentId: fields.get('parentId') || null } : {}),
      ...(brand ? { logoUrl: edit && 'logoUrl' in edit ? edit.logoUrl ?? null : null } : {}),
    }
    setBusy(true); setError(''); setErrorField(undefined)
    try { await save(value, edit?.id); await reload(); setOpen(false); setEdit(null); form.reset() }
    catch (cause) { setError(catalogError(cause)); setErrorField(catalogErrorField(cause)) }
    finally { setBusy(false) }
  }
  const fieldError = (name: string) => error && errorField === name && <p role="alert" className="text-sm text-accent">{error}</p>
  const form = <form key={edit?.id ?? 'new'} className="mt-4 grid gap-3" onSubmit={submit}>
      <label className="grid gap-1">Tên *<input className={input} name="name" defaultValue={edit?.name} required maxLength={100}
        onChange={event => {
          const slug = event.currentTarget.form?.elements.namedItem('slug') as HTMLInputElement | null
          if (slug && !slug.dataset.edited && !edit) slug.value = slugify(event.currentTarget.value)
        }} />{fieldError('name')}</label>
      <label className="grid gap-1">Slug *<input className={input} name="slug" defaultValue={edit?.slug} required maxLength={120}
        pattern="[a-z0-9]+(-[a-z0-9]+)*" title="Chỉ dùng chữ thường không dấu, số và dấu gạch ngang"
        onChange={event => { event.currentTarget.dataset.edited = 'true' }} />{fieldError('slug')}</label>
      {(category || brand) && <>
        <label className="grid gap-1">Mô tả<textarea className={input} name="description" rows={3} defaultValue={edit && 'description' in edit ? edit.description : ''} /></label>
        {category && <>
          <label className="grid gap-1">URL ảnh<input className={input} name="imageUrl" type="url" value={imageUrl} onChange={e => setImageUrl(e.target.value)} /></label>
          {/^https?:\/\//.test(imageUrl) && <img src={imageUrl} alt="Ảnh xem trước danh mục" className="h-24 w-24 rounded-md object-cover" />}
          <label className="grid gap-1">Thứ tự<input className={input} name="sortOrder" type="number" min="0" step="1" required defaultValue={edit && 'sortOrder' in edit ? edit.sortOrder : 0} /></label>
          <label className="grid gap-1">Danh mục cha<select className={input} name="parentId" defaultValue={edit && 'parentId' in edit ? edit.parentId ?? '' : ''}>
            <option value="">Không có</option>{categories.filter(item => item.id !== edit?.id).map(item => <option key={item.id} value={item.id}>{item.name}</option>)}
          </select></label>
        </>}
        <label className="flex items-center gap-2"><input name="active" type="checkbox" defaultChecked={edit && 'active' in edit ? edit.active : true} />Đang hoạt động</label>
      </>}
      {error && !errorField && <p role="alert" className="text-sm text-accent">{error}</p>}
      <div className="flex gap-2"><button className={button} disabled={busy}>{busy ? 'Đang lưu…' : edit ? 'Cập nhật' : 'Thêm mới'}</button>
        <button type="button" disabled={busy} className={secondary} onClick={() => setOpen(false)}>Hủy</button></div>
    </form>
  return <section className="rounded-lg border border-line bg-white p-5">
    <header className="flex items-center justify-between gap-3"><h2 className="text-xl font-bold">{title} · {items.length}</h2>
      <button type="button" className={button} onClick={() => select(null)}>+ Thêm mới</button></header>
    {error && !open && <p role="alert" className="mt-3 text-sm text-accent">{error}</p>}
    <div className="mt-5 overflow-x-auto"><table className="w-full text-left text-sm"><thead className="bg-panel text-muted"><tr>
      <th className="p-3">Tên</th><th className="p-3">Slug</th>{category && <><th className="p-3">Thứ tự</th><th className="p-3">Danh mục cha</th></>}
      {(category || brand) && <th className="p-3">Trạng thái</th>}<th className="p-3">Thao tác</th></tr></thead>
      <tbody className="divide-y divide-line">{items.map(item => <tr key={item.id}>
        <td className="p-3 font-semibold">{item.name}</td><td className="p-3 text-muted">{item.slug}</td>
        {category && 'sortOrder' in item && <><td className="p-3">{item.sortOrder}</td><td className="p-3">{categories.find(parent => parent.id === item.parentId)?.name ?? 'Không có'}</td></>}
        {'active' in item && <td className="p-3">{item.active ? 'Hoạt động' : 'Tạm ngừng'}</td>}
        <td className="p-3"><div className="flex gap-3"><button type="button" disabled={busy} className="text-primary underline" onClick={() => select(item)}>Sửa</button>
          <button type="button" disabled={busy} className="text-accent underline" onClick={async () => {
            if (!confirm(`Xóa ${title.toLowerCase()} “${item.name}”?${category || brand ? ' Mục này sẽ được ngừng hoạt động.' : ''}`)) return
            setBusy(true); setError(''); setErrorField(undefined)
            try { await remove(item.id); await reload(); if (edit?.id === item.id) setEdit(null) }
            catch (cause) { setError(catalogError(cause)) }
            finally { setBusy(false) }
          }}>Xóa</button></div></td>
      </tr>)}</tbody></table></div>
    {!items.length && <p className="mt-4 text-sm text-muted">Chưa có {title.toLowerCase()}.</p>}
    {open && <CatalogDrawer title={`${edit ? 'Sửa' : 'Thêm'} ${title.toLowerCase()}`} busy={busy} onClose={() => setOpen(false)}>{form}</CatalogDrawer>}
  </section>
}
