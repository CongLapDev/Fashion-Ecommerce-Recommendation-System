export type AdminSearchKind = 'products' | 'orders' | 'users'
export type AdminSearchItem = {
  key: string
  kind: AdminSearchKind
  title: string
  detail: string
  meta: string
  href: string
  image?: string | null
}
export type AdminSearchGroup = { items: AdminSearchItem[]; loading: boolean; error: string }
export type AdminSearchGroups = Record<AdminSearchKind, AdminSearchGroup>
