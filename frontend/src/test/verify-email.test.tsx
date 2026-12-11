import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { api, ApiError } from '../api/client'
import { VerifyEmailPage } from '../pages/EmailActionPages'

vi.mock('../api/client', async importOriginal => ({
  ...await importOriginal<typeof import('../api/client')>(), api: vi.fn(),
}))
beforeEach(() => vi.resetAllMocks())
afterEach(cleanup)
function mount(url = '/verify-email?token=test-token') {
  render(<MemoryRouter initialEntries={[url]}><Routes>
    <Route path="/verify-email" element={<VerifyEmailPage />} />
    <Route path="/login" element={<h1>Trang đăng nhập</h1>} />
  </Routes></MemoryRouter>)
}

it('blocks repeated verification and replaces the successful action with login navigation', async () => {
  let finish!: () => void
  vi.mocked(api).mockReturnValue(new Promise<void>(resolve => { finish = resolve }))
  mount()
  expect(api).not.toHaveBeenCalled()
  const button = screen.getByRole('button', { name: 'Xác minh email' })
  fireEvent.click(button)
  fireEvent.click(button)
  expect(button).toBeDisabled()
  expect(api).toHaveBeenCalledTimes(1)
  expect(api).toHaveBeenCalledWith('/v1/auth/verify-email', { method: 'POST', body: JSON.stringify({ token: 'test-token' }) })
  await act(async () => finish())
  expect(screen.getByRole('status')).toHaveTextContent('Email đã được xác minh')
  expect(screen.queryByRole('button')).not.toBeInTheDocument()
  fireEvent.click(screen.getByRole('link', { name: 'Quay về trang đăng nhập' }))
  expect(screen.getByRole('heading', { name: 'Trang đăng nhập' })).toBeInTheDocument()
  expect(api).toHaveBeenCalledTimes(1)
})

it('offers a new email instead of repeatedly submitting an invalid token', async () => {
  vi.mocked(api).mockRejectedValue(new ApiError(400, 'INVALID_OR_EXPIRED_TOKEN'))
  mount()
  fireEvent.click(screen.getByRole('button', { name: 'Xác minh email' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('hãy yêu cầu email xác minh mới')
  expect(screen.getByRole('link', { name: 'Gửi lại email xác minh' })).toHaveAttribute('href', '/resend-verification')
  expect(screen.queryByRole('button')).not.toBeInTheDocument()
})

it('allows retry after a temporary failure and clears the error on success', async () => {
  vi.mocked(api).mockRejectedValueOnce(new ApiError(503, 'NETWORK_UNAVAILABLE')).mockResolvedValueOnce(undefined)
  mount()
  fireEvent.click(screen.getByRole('button', { name: 'Xác minh email' }))
  await screen.findByRole('alert')
  fireEvent.click(screen.getByRole('button', { name: 'Xác minh email' }))
  await screen.findByRole('link', { name: 'Quay về trang đăng nhập' })
  expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  expect(api).toHaveBeenCalledTimes(2)
})

it('does not call the API when the verification token is missing', () => {
  mount('/verify-email')
  fireEvent.click(screen.getByRole('button', { name: 'Xác minh email' }))
  expect(screen.getByRole('alert')).toHaveTextContent('Liên kết thiếu mã xác minh')
  expect(screen.queryByRole('button')).not.toBeInTheDocument()
  expect(api).not.toHaveBeenCalled()
})
