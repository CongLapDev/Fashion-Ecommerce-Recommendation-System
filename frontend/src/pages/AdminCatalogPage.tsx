import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { adminCatalogApi } from '../api/catalog'
import { getErrorMessage } from '../utils/errors.js'
import type { Brand, Category, Page, Product, ProductImage, Tag, Variant } from '../types/catalog'

const input = 'w-full rounded-md border border-line bg-white px-3 py-2'
const button = 'rounded-md bg-primary px-4 py-2 font-semibold text-white disabled:opacity-50'
const pageSize = 20
const slugify = (value: string) =>
  value.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/đ/g, 'd')
    .replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '')

export function AdminCatalogPage() {
  const [productPage, setProductPage] = useState<Page<Product> | null>(null)
  const [page, setPage] = useState(0)
  const [categories, setCategories] = useState<Category[]>([])
  const [brands, setBrands] = useState<Brand[]>([])
  const [tags, setTags] = useState<Tag[]>([])
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [editing, setEditing] = useState<Product | null>(null)
  const [busy, setBusy] = useState(false)

  const load = useCallback(async () => {
    try {
      const [productPage, categoryItems, brandItems, tagItems] = await Promise.all([
        adminCatalogApi.products(page, pageSize),
        adminCatalogApi.categories(),
        adminCatalogApi.brands(),
        adminCatalogApi.tags(),
      ])
      setProductPage(productPage)
      setCategories(categoryItems)
      setBrands(brandItems)
      setTags(tagItems)
    } catch (cause) {
      setError(getErrorMessage(cause))
    }
  }, [page])

  const products = productPage?.content ?? []

  useEffect(() => {
    void load()
  }, [load])

  async function productSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setBusy(true)
    setError('')
    const form = event.currentTarget
    const fields = new FormData(form)
    try {
      await adminCatalogApi.saveProduct({
        categoryId: fields.get('categoryId'),
        brandId: fields.get('brandId'),
        name: fields.get('name'),
        slug: fields.get('slug'),
        description: fields.get('description'),
        status: fields.get('status'),
        gender: fields.get('gender') || null,
        style: fields.get('style'),
        material: fields.get('material'),
        basePrice: Number(fields.get('basePrice')),
        tagIds: fields.getAll('tagIds'),
      }, editing?.id)
      setEditing(null)
      setNotice('Đã lưu sản phẩm.')
      await load()
      form.reset()
    } catch (cause) {
      setError(getErrorMessage(cause))
    } finally {
      setBusy(false)
    }
  }

  async function removeProduct(id: string) {
    if (!confirm('Ngừng bán sản phẩm này?')) return
    try {
      await adminCatalogApi.deleteProduct(id)
      setNotice('Đã chuyển sản phẩm sang trạng thái ngừng bán.')
      await load()
    } catch (cause) {
      setError(getErrorMessage(cause))
    }
  }

  async function variantSubmit(event: FormEvent<HTMLFormElement>, productId: string) {
    event.preventDefault()
    const form = event.currentTarget
    const fields = new FormData(form)
    try {
      await adminCatalogApi.saveVariant(productId, {
        sku: fields.get('sku'),
        size: fields.get('size'),
        color: fields.get('color'),
        colorHex: fields.get('colorHex') || null,
        price: Number(fields.get('price')),
        originalPrice: fields.get('originalPrice') ? Number(fields.get('originalPrice')) : null,
        active: true,
      })
      setNotice('Đã thêm phiên bản.')
      await load()
      form.reset()
    } catch (cause) {
      setError(getErrorMessage(cause))
    }
  }

  async function changeVariant(productId: string, variant: Variant) {
    try {
      if (variant.active) {
        await adminCatalogApi.deleteVariant(productId, variant.id)
        setNotice('Đã ẩn phiên bản.')
      } else {
        await adminCatalogApi.activateVariant(productId, variant.id)
        setNotice('Đã kích hoạt lại phiên bản.')
      }
      await load()
    } catch (cause) {
      setError(getErrorMessage(cause))
    }
  }

  async function imageSubmit(event: FormEvent<HTMLFormElement>, productId: string) {
    event.preventDefault()
    const form = event.currentTarget
    const fields = new FormData(form)
    const file = fields.get('file')
    if (!(file instanceof File) || !file.size) return
    try {
      await adminCatalogApi.uploadImage(
        productId,
        file,
        Number(fields.get('sortOrder')),
        fields.get('primary') === 'on',
      )
      setNotice('Đã tải ảnh sản phẩm.')
      await load()
      form.reset()
    } catch (cause) {
      setError(getErrorMessage(cause))
    }
  }

  async function setPrimaryImage(productId: string, image: ProductImage) {
    try {
      await adminCatalogApi.updateImage(productId, image.id, image.sortOrder, true)
      setNotice('Đã đổi ảnh đại diện.')
      await load()
    } catch (cause) {
      setError(getErrorMessage(cause))
    }
  }

  async function moveImage(product: Product, imageIndex: number, direction: -1 | 1) {
    const targetIndex = imageIndex + direction
    if (targetIndex < 0 || targetIndex >= product.images.length) return
    const current = product.images[imageIndex]
    const target = product.images[targetIndex]
    try {
      const updates = [
        { image: current, sortOrder: target.sortOrder },
        { image: target, sortOrder: current.sortOrder },
      ].sort((left, right) => Number(left.image.primary) - Number(right.image.primary))
      for (const update of updates) {
        await adminCatalogApi.updateImage(
          product.id,
          update.image.id,
          update.sortOrder,
          update.image.primary,
        )
      }
      setNotice('Đã cập nhật thứ tự ảnh.')
      await load()
    } catch (cause) {
      setError(getErrorMessage(cause))
    }
  }

  return (
    <main className="min-h-screen bg-canvas">
      <header className="border-b border-line bg-primary text-white">
        <div className="mx-auto flex max-w-7xl items-center justify-between px-5 py-5">
          <div>
            <p className="text-xs font-bold uppercase tracking-[.18em] text-primary-soft">Khu vực quản trị</p>
            <h1 className="font-display text-2xl font-bold">Catalog HCL Fashion</h1>
          </div>
          <Link className="rounded border border-white/40 px-4 py-2 text-white" to="/">Xem cửa hàng</Link>
        </div>
      </header>
      <div className="mx-auto grid max-w-7xl gap-8 px-5 py-8 xl:grid-cols-[380px_1fr]">
        <aside className="space-y-6">
          <section className="rounded-lg border border-line bg-white p-5">
            <h2 className="text-lg font-bold">{editing ? 'Sửa sản phẩm' : 'Tạo sản phẩm'}</h2>
            <form key={editing?.id ?? 'new'} onSubmit={productSubmit} className="mt-4 grid gap-3">
              <input className={input} name="name" placeholder="Tên sản phẩm" defaultValue={editing?.name}
                onBlur={event => {
                  const slug = event.currentTarget.form?.elements.namedItem('slug') as HTMLInputElement
                  if (slug && !slug.value) slug.value = slugify(event.currentTarget.value)
                }} required />
              <input className={input} name="slug" placeholder="duong-dan-san-pham" defaultValue={editing?.slug} required />
              <select className={input} name="categoryId" defaultValue={editing?.category.id} required>
                <option value="">Chọn danh mục</option>
                {categories.map(item => <option key={item.id} value={item.id}>{item.name}</option>)}
              </select>
              <select className={input} name="brandId" defaultValue={editing?.brand.id} required>
                <option value="">Chọn thương hiệu</option>
                {brands.map(item => <option key={item.id} value={item.id}>{item.name}</option>)}
              </select>
              <input className={input} name="basePrice" type="number" min="0" placeholder="Giá cơ bản"
                defaultValue={editing?.basePrice} required />
              <div className="grid grid-cols-2 gap-3">
                <select className={input} name="status" defaultValue={editing?.status ?? 'ACTIVE'}>
                  <option value="ACTIVE">Đang bán</option>
                  <option value="INACTIVE">Tạm ẩn</option>
                  <option value="DRAFT">Bản nháp</option>
                  <option value="DISCONTINUED">Ngừng bán</option>
                </select>
                <select className={input} name="gender" defaultValue={editing?.gender ?? ''}>
                  <option value="">Không phân loại</option>
                  <option value="MALE">Nam</option>
                  <option value="FEMALE">Nữ</option>
                  <option value="UNISEX">Unisex</option>
                </select>
              </div>
              <input className={input} name="style" placeholder="Phong cách" defaultValue={editing?.style} />
              <input className={input} name="material" placeholder="Chất liệu" defaultValue={editing?.material} />
              <textarea className={input} name="description" rows={4} placeholder="Mô tả"
                defaultValue={editing?.description} />
              <label className="text-sm font-semibold">
                Nhãn sản phẩm
                <select className={`${input} mt-2 min-h-28`} name="tagIds" multiple
                  defaultValue={editing?.tags.map(item => item.id)}>
                  {tags.map(item => <option key={item.id} value={item.id}>{item.name}</option>)}
                </select>
              </label>
              <button className={button} disabled={busy}>{busy ? 'Đang lưu…' : 'Lưu sản phẩm'}</button>
              {editing && <button type="button" className="rounded border border-line px-4 py-2"
                onClick={() => setEditing(null)}>Hủy chỉnh sửa</button>}
            </form>
          </section>
          <ReferenceManager title="Danh mục" items={categories} save={adminCatalogApi.saveCategory}
            remove={adminCatalogApi.deleteCategory} reload={load} />
          <ReferenceManager title="Thương hiệu" items={brands} save={adminCatalogApi.saveBrand}
            remove={adminCatalogApi.deleteBrand} reload={load} />
          <ReferenceManager title="Nhãn" items={tags} save={adminCatalogApi.saveTag}
            remove={adminCatalogApi.deleteTag} reload={load} />
        </aside>
        <section>
          <div className="mb-5 flex items-end justify-between">
            <div>
              <p className="text-xs font-bold uppercase tracking-[.18em] text-accent">
                {productPage?.totalElements ?? 0} sản phẩm
              </p>
              <h2 className="mt-2 text-3xl font-bold">Danh sách sản phẩm</h2>
            </div>
          </div>
          {notice && <p className="mb-4 border-l-4 border-primary bg-primary-soft p-3">{notice}</p>}
          {error && <p className="mb-4 border-l-4 border-accent bg-red-50 p-3 text-red-900">{error}</p>}
          <div className="space-y-4">
            {products.map(product => (
              <details key={product.id} className="rounded-lg border border-line bg-white">
                <summary className="flex cursor-pointer list-none items-center gap-4 p-4">
                  <div className="size-16 shrink-0 overflow-hidden bg-panel">
                    {product.images[0] && <img className="size-full object-cover" src={product.images[0].imageUrl} alt="" />}
                  </div>
                  <div className="min-w-0 flex-1">
                    <h3 className="truncate font-semibold">{product.name}</h3>
                    <p className="mt-1 text-sm text-muted">{product.brand.name} · {product.category.name} · {product.status}</p>
                  </div>
                  <button type="button" className="text-sm text-primary underline"
                    onClick={event => {
                      event.preventDefault()
                      setEditing(product)
                      scrollTo({ top: 0, behavior: 'smooth' })
                    }}>Sửa</button>
                  <button type="button" className="text-sm text-accent underline"
                    onClick={event => {
                      event.preventDefault()
                      void removeProduct(product.id)
                    }}>Ngừng bán</button>
                </summary>
                <div className="grid gap-6 border-t border-line p-4 lg:grid-cols-2">
                  <div>
                    <h4 className="font-semibold">Phiên bản</h4>
                    <ul className="my-3 space-y-2 text-sm">
                      {product.variants.map(variant => (
                        <li key={variant.id}
                          className={`flex items-center justify-between border-b border-line pb-2 ${variant.active ? '' : 'opacity-55'}`}>
                          <span className={variant.active ? '' : 'line-through'}>
                            {variant.sku} · {variant.color} {variant.size}
                            {!variant.active && <span className="ml-2 rounded bg-panel px-2 py-0.5 text-xs no-underline">Đã ẩn</span>}
                          </span>
                          <button className={variant.active ? 'text-accent' : 'text-primary'}
                            onClick={() => void changeVariant(product.id, variant)}>
                            {variant.active ? 'Ẩn' : 'Kích hoạt lại'}
                          </button>
                        </li>
                      ))}
                    </ul>
                    <form onSubmit={event => variantSubmit(event, product.id)} className="grid grid-cols-2 gap-2">
                      <input className={input} name="sku" placeholder="SKU" required />
                      <input className={input} name="price" type="number" min="0" placeholder="Giá" required />
                      <input className={input} name="size" placeholder="Kích cỡ" />
                      <input className={input} name="color" placeholder="Màu" />
                      <input className={input} name="colorHex" placeholder="#3F5A3C" />
                      <input className={input} name="originalPrice" type="number" min="0" placeholder="Giá gốc" />
                      <button className={`${button} col-span-2`}>Thêm phiên bản</button>
                    </form>
                  </div>
                  <div>
                    <h4 className="font-semibold">Ảnh Cloudinary</h4>
                    <div className="my-3 grid grid-cols-4 gap-2">
                      {product.images.map((image, imageIndex) => (
                        <div key={image.id} className="relative bg-panel">
                          <img className="aspect-[3/4] w-full object-cover" src={image.imageUrl} alt="" />
                          <button className="absolute right-1 top-1 bg-white px-2 py-1 text-xs text-accent"
                            onClick={async () => {
                              try {
                                await adminCatalogApi.deleteImage(product.id, image.id)
                                await load()
                              } catch (cause) {
                                setError(getErrorMessage(cause))
                              }
                            }}>Xóa</button>
                          <label className="absolute left-1 top-1 flex items-center gap-1 bg-white px-2 py-1 text-xs">
                            <input type="radio" name={`primary-${product.id}`} checked={image.primary}
                              onChange={() => void setPrimaryImage(product.id, image)} />
                            Chính
                          </label>
                          <div className="absolute inset-x-0 bottom-0 flex justify-center gap-3 bg-white/95 py-1 text-sm">
                            <button disabled={imageIndex === 0}
                              onClick={() => void moveImage(product, imageIndex, -1)} aria-label="Đưa ảnh lên">↑</button>
                            <span>{image.sortOrder}</span>
                            <button disabled={imageIndex === product.images.length - 1}
                              onClick={() => void moveImage(product, imageIndex, 1)} aria-label="Đưa ảnh xuống">↓</button>
                          </div>
                        </div>
                      ))}
                    </div>
                    <form onSubmit={event => imageSubmit(event, product.id)} className="grid gap-2 sm:grid-cols-2">
                      <input className={input} name="file" type="file" accept="image/*" required />
                      <input className={input} name="sortOrder" type="number" min="0" defaultValue={product.images.length}
                        aria-label="Thứ tự ảnh" required />
                      <label className="flex items-center gap-2 text-sm">
                        <input name="primary" type="checkbox" /> Đặt làm ảnh đại diện
                      </label>
                      <button className={button}>Tải ảnh</button>
                    </form>
                  </div>
                </div>
              </details>
            ))}
          </div>
          {productPage && productPage.totalPages > 1 && (
            <nav className="mt-8 flex items-center justify-center gap-3" aria-label="Phân trang sản phẩm quản trị">
              <button className="rounded border border-line bg-white px-4 py-2 disabled:opacity-40"
                disabled={productPage.page === 0} onClick={() => setPage(current => current - 1)}>
                Trang trước
              </button>
              <span className="text-sm text-muted">
                Trang {productPage.page + 1} / {productPage.totalPages}
              </span>
              <button className="rounded border border-line bg-white px-4 py-2 disabled:opacity-40"
                disabled={productPage.last} onClick={() => setPage(current => current + 1)}>
                Trang sau
              </button>
            </nav>
          )}
        </section>
      </div>
    </main>
  )
}

type RefItem = { id: string; name: string; slug: string; active?: boolean }

function ReferenceManager({ title, items, save, remove, reload }: {
  title: string
  items: RefItem[]
  save: (value: object, id?: string) => Promise<unknown>
  remove: (id: string) => Promise<unknown>
  reload: () => Promise<void>
}) {
  const [edit, setEdit] = useState<RefItem | null>(null)
  const [error, setError] = useState('')

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = event.currentTarget
    const fields = new FormData(form)
    try {
      await save({ name: fields.get('name'), slug: fields.get('slug'), active: true, sortOrder: 0 }, edit?.id)
      setEdit(null)
      form.reset()
      await reload()
    } catch (cause) {
      setError(getErrorMessage(cause))
    }
  }

  return (
    <section className="rounded-lg border border-line bg-white p-5">
      <h2 className="font-bold">{title}</h2>
      {error && <p className="mt-2 text-sm text-accent">{error}</p>}
      <form key={edit?.id ?? 'new'} className="mt-3 grid gap-2" onSubmit={submit}>
        <input className={input} name="name" defaultValue={edit?.name} placeholder="Tên" required />
        <input className={input} name="slug" defaultValue={edit?.slug} placeholder="duong-dan" required />
        <button className={button}>{edit ? 'Cập nhật' : 'Thêm mới'}</button>
      </form>
      <ul className="mt-4 max-h-48 space-y-2 overflow-auto text-sm">
        {items.map(item => (
          <li key={item.id} className="flex justify-between gap-2">
            <span className="truncate">{item.name}</span>
            <span className="flex gap-2">
              <button className="text-primary" onClick={() => setEdit(item)}>Sửa</button>
              <button className="text-accent" onClick={async () => {
                try {
                  await remove(item.id)
                  await reload()
                } catch (cause) {
                  setError(getErrorMessage(cause))
                }
              }}>Xóa</button>
            </span>
          </li>
        ))}
      </ul>
    </section>
  )
}
