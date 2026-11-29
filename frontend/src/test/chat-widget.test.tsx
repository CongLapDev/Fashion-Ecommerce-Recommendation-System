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
  const launcher = screen.getByRole('button', { name: 'Mở tư vấn HCL' })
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
