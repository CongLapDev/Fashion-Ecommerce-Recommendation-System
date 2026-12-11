import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, expect, it, vi } from 'vitest'
import { ChatWidget } from '../components/ChatWidget'
import { useChatbot, type ChatTurn } from '../hooks/useChatbot'
import { isChatResult, type ChatProduct } from '../api/chatbot'

vi.mock('../auth/auth-context', () => ({ useAuth: () => ({ userId: null, ready: true }) }))
vi.mock('../hooks/useChatbot')
afterEach(cleanup)

function setup(turns: ChatTurn[] = []) {
  const state = { turns, busy: false, status: '', error: '', send: vi.fn(), stop: vi.fn(), reset: vi.fn(), canRetry: false, retryLabel: 'Thử lại', retry: vi.fn() }
  vi.mocked(useChatbot).mockReturnValue(state)
  render(<MemoryRouter><ChatWidget /></MemoryRouter>)
  const launcher = screen.getByRole('button', { name: 'Mở tư vấn' })
  fireEvent.click(launcher)
  return { state, launcher }
}

it('focuses the message input and restores the launcher on Escape', () => {
  const { launcher } = setup()
  expect(screen.getByLabelText('Tin nhắn tư vấn')).toHaveFocus()
  fireEvent.keyDown(screen.getByRole('dialog'), { key: 'Escape' })
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(launcher).toHaveFocus()
})

it('submits a bounded plain text message and keeps an accessible empty state', () => {
  const { state } = setup()
  const input = screen.getByLabelText('Tin nhắn tư vấn')
  expect(input).toHaveAttribute('maxlength', '2000')
  expect(screen.getByText('Bạn đang tìm trang phục nào?')).toBeInTheDocument()
  fireEvent.change(input, { target: { value: 'Áo trắng size L' } })
  fireEvent.click(screen.getByRole('button', { name: 'Gửi' }))
  expect(state.send).toHaveBeenCalledWith('Áo trắng size L')
  expect(input).toHaveValue('')
})

it('sends the size starter with its explicit topic instead of asking AI to infer the button purpose', () => {
  const { state } = setup()
  fireEvent.click(screen.getByRole('button', { name: 'Hướng dẫn chọn size' }))
  expect(state.send).toHaveBeenCalledWith('Hướng dẫn chọn size', 'SIZE_GUIDE')
})

const product: ChatProduct = { variantId: 'variant', productId: 'product', name: 'Áo sơ mi HCL', slug: 'ao-so-mi-hcl',
  imageUrl: null, size: null, color: 'Trắng', price: 450000, material: null, availableSizes: ['M', 'L', 'XL'] }
function turn(item: ChatProduct): ChatTurn {
  return { request: { sessionId: 'session', turnId: 'turn', message: 'Tìm áo sơ mi' }, result: {
    sessionId: 'session', turnId: 'turn', reply: 'Bạn muốn tìm trang phục nam hay nữ?', products: [item],
    suggestedActions: [{ id: 'GENDER_MALE', label: 'Nam' }, { id: 'GENDER_FEMALE', label: 'Nữ' }],
  } }
}

it('lists available sizes without selecting one when the user has not requested a size', () => {
  setup([turn(product)])
  expect(screen.getByText('Còn size: M, L, XL · Trắng')).toBeInTheDocument()
  expect(screen.queryByText(/^Size [MLX]/)).not.toBeInTheDocument()
})

it('shows the explicit selected size instead of substituting an available size', () => {
  setup([turn({ ...product, size: 'L' })])
  expect(screen.getByText('Size L · Trắng')).toBeInTheDocument()
  expect(screen.queryByText(/Còn size:/)).not.toBeInTheDocument()
})

it('renders the server reply and sends server-owned gender action IDs unchanged', () => {
  const { state } = setup([turn(product)])
  expect(screen.getByText('Bạn muốn tìm trang phục nam hay nữ?')).toBeInTheDocument()
  fireEvent.click(screen.getByRole('button', { name: 'Nữ' }))
  expect(state.send).toHaveBeenCalledWith('Nữ', 'GENDER_FEMALE')
})

it.each([null, 'M,L', ['M', 42], [''], [{}]])('rejects malformed supplied availableSizes: %j', availableSizes => {
  const result = turn(product).result!
  expect(isChatResult({ ...result, products: [{ ...product, availableSizes }] })).toBe(false)
})

it('accepts older result cards without availableSizes and never invents a selected size', () => {
  const { availableSizes: omitted, ...legacy } = product
  expect(omitted).toEqual(['M', 'L', 'XL'])
  expect(isChatResult(turn(legacy).result)).toBe(true)
  setup([turn(legacy)])
  expect(screen.getByText('Trắng')).toBeInTheDocument()
  expect(screen.queryByText(/Còn size:|^Size /)).not.toBeInTheDocument()
})

it('keeps restart in options and resets only when explicitly requested', () => {
  const { state } = setup([turn(product)])
  expect(screen.getByRole('heading', { name: 'Tư vấn' })).toBeInTheDocument()
  expect(screen.queryByRole('button', { name: 'Bắt đầu lại' })).not.toBeInTheDocument()
  expect(screen.queryByRole('button', { name: 'Cuộc trò chuyện mới' })).not.toBeInTheDocument()
  fireEvent.change(screen.getByLabelText('Tin nhắn tư vấn'), { target: { value: 'Đang soạn' } })
  fireEvent.click(screen.getByRole('button', { name: 'Tùy chọn tư vấn' }))
  expect(state.reset).not.toHaveBeenCalled()
  fireEvent.click(screen.getByRole('button', { name: 'Cuộc trò chuyện mới' }))
  expect(state.reset).toHaveBeenCalledOnce()
  expect(screen.getByLabelText('Tin nhắn tư vấn')).toHaveValue('')
  expect(screen.getByLabelText('Tin nhắn tư vấn')).toHaveFocus()
})

it('shows user-provided contact links without sending a chat request', () => {
  const { state } = setup()
  fireEvent.click(screen.getByRole('button', { name: 'Liên hệ quản trị viên' }))
  expect(screen.getByText('0967317150')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: /Gọi điện/ })).toHaveAttribute('href', 'tel:0967317150')
  expect(screen.getByRole('link', { name: /Gọi điện/ })).toHaveFocus()
  expect(screen.getByRole('link', { name: /Zalo/ })).toHaveAttribute('href', 'https://zalo.me/0967317150')
  expect(screen.getByRole('link', { name: /Telegram/ })).toHaveAttribute('href', 'https://t.me/Lapdzvll')
  for (const name of [/Zalo/, /Telegram/]) {
    const link = screen.getByRole('link', { name })
    expect(link).toHaveAttribute('target', '_blank')
    expect(link).toHaveAttribute('rel', 'noopener noreferrer')
  }
  expect(state.send).not.toHaveBeenCalled()
  expect(state.reset).not.toHaveBeenCalled()
})

it('opens a suggested administrator contact locally without spending an AI turn', () => {
  const previous = turn(product)
  previous.result!.suggestedActions = [{ id: 'CONTACT_ADMIN', label: 'Nhờ quản trị viên tư vấn' }]
  const { state } = setup([previous])
  fireEvent.click(screen.getByRole('button', { name: 'Nhờ quản trị viên tư vấn' }))
  expect(screen.getByRole('link', { name: /Zalo/ })).toHaveAttribute('href', 'https://zalo.me/0967317150')
  expect(state.send).not.toHaveBeenCalled()
  expect(state.reset).not.toHaveBeenCalled()
})

it('closes options and contact with Escape before closing the conversation', () => {
  setup()
  const dialog = screen.getByRole('dialog')
  const toggle = screen.getByRole('button', { name: 'Tùy chọn tư vấn' })
  fireEvent.click(toggle)
  fireEvent.keyDown(dialog, { key: 'Escape' })
  expect(screen.getByRole('dialog')).toBeInTheDocument()
  expect(toggle).toHaveFocus()
  expect(toggle).toHaveAttribute('aria-expanded', 'false')
  const contact = screen.getByRole('button', { name: 'Liên hệ quản trị viên' })
  fireEvent.click(contact)
  fireEvent.keyDown(dialog, { key: 'Escape' })
  expect(screen.queryByRole('region', { name: 'Liên hệ quản trị viên' })).not.toBeInTheDocument()
  expect(contact).toHaveFocus()
  expect(screen.getByRole('dialog')).toBeInTheDocument()
})

it('preserves existing conversation and draft when closed and reopened', () => {
  const { state, launcher } = setup([turn(product)])
  fireEvent.change(screen.getByLabelText('Tin nhắn tư vấn'), { target: { value: 'Đang soạn' } })
  fireEvent.click(screen.getByRole('button', { name: 'Đóng tư vấn' }))
  fireEvent.click(launcher)
  expect(screen.getByText(product.name)).toBeInTheDocument()
  expect(screen.getByLabelText('Tin nhắn tư vấn')).toHaveValue('Đang soạn')
  expect(state.reset).not.toHaveBeenCalled()
})
