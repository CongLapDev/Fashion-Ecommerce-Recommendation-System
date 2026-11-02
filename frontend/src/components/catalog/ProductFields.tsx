import type { ReactNode } from 'react'
import type { Brand, Category, Tag } from '../../types/catalog'
import type { ProductFormValue } from './productFormModel'
import { input, slugify } from './catalogForm'

export function ProductFields({ value, onChange, categories, brands, tags, errors, disabled = false }: {
  value: ProductFormValue; onChange: (value: ProductFormValue) => void; categories: Category[]; brands: Brand[]; tags: Tag[]
  errors: Record<string, string>; disabled?: boolean
}) {
  function set<K extends keyof ProductFormValue>(name: K, next: ProductFormValue[K]) { onChange({ ...value, [name]: next }) }
  const field = (name: string, title: string, children: ReactNode) => <label className="grid gap-1 text-sm font-semibold">{title}{children}
    {errors[name] && <span role="alert" className="text-sm font-normal text-accent">{errors[name]}</span>}</label>
  return <fieldset disabled={disabled} className="grid min-w-0 gap-4 sm:grid-cols-2">
    {field('name', 'Tên sản phẩm *', <input className={input} name="name" required maxLength={300} value={value.name} onChange={e => set('name', e.target.value)}
      onBlur={() => { if (!value.slug) set('slug', slugify(value.name)) }} />)}
    {field('slug', 'Slug *', <input className={input} name="slug" required maxLength={350} pattern="[a-z0-9]+(-[a-z0-9]+)*" title="Chữ thường không dấu, số và dấu gạch ngang" value={value.slug} onChange={e => set('slug', e.target.value)} />)}
    {field('categoryId', 'Danh mục *', <select className={input} name="categoryId" required value={value.categoryId} onChange={e => set('categoryId', e.target.value)}>
      <option value="">Chọn danh mục</option>{categories.map(item => <option key={item.id} value={item.id}>{item.name}{!item.active ? ' (Tạm ngừng)' : ''}</option>)}</select>)}
    {field('brandId', 'Thương hiệu *', <select className={input} name="brandId" required value={value.brandId} onChange={e => set('brandId', e.target.value)}>
      <option value="">Chọn thương hiệu</option>{brands.map(item => <option key={item.id} value={item.id}>{item.name}{!item.active ? ' (Tạm ngừng)' : ''}</option>)}</select>)}
    {field('basePrice', 'Giá gốc *', <input className={input} name="basePrice" type="number" required min="0" step="0.01" value={value.basePrice} onChange={e => set('basePrice', e.target.value)} />)}
    {field('gender', 'Giới tính', <select className={input} name="gender" value={value.gender} onChange={e => set('gender', e.target.value as ProductFormValue['gender'])}>
      <option value="">Không phân loại</option><option value="MALE">Nam</option><option value="FEMALE">Nữ</option><option value="UNISEX">Dùng chung</option></select>)}
    {field('style', 'Phong cách', <input className={input} name="style" maxLength={50} value={value.style} onChange={e => set('style', e.target.value)} />)}
    {field('material', 'Chất liệu', <input className={input} name="material" maxLength={100} value={value.material} onChange={e => set('material', e.target.value)} />)}
    <div className="sm:col-span-2">{field('description', 'Mô tả', <textarea className={input} name="description" rows={5} value={value.description} onChange={e => set('description', e.target.value)} />)}</div>
    <div className="sm:col-span-2">{field('tagIds', 'Tags', <select className={`${input} min-h-28`} name="tagIds" multiple value={value.tagIds}
      onChange={e => set('tagIds', Array.from(e.target.selectedOptions, item => item.value))}>{tags.map(item => <option key={item.id} value={item.id}>{item.name}</option>)}</select>)}</div>
  </fieldset>
}
