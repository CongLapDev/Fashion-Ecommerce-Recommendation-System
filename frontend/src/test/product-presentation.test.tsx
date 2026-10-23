import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, expect, it } from 'vitest'
import { ProductDescription } from '../components/ProductDescription'
import { sortProductSizes } from '../utils/productSizes'

afterEach(cleanup)

it('sorts letter sizes and XL aliases without changing the input or labels', () => {
  const sizes = ['XL', 'M', '3XL', 'XS', '2XL', 'S', 'XXS', 'L', 'M']
  expect(sortProductSizes(sizes)).toEqual(['XXS', 'XS', 'S', 'M', 'L', 'XL', '2XL', '3XL'])
  expect(sizes).toEqual(['XL', 'M', '3XL', 'XS', '2XL', 'S', 'XXS', 'L', 'M'])
})
it('sorts numerical, decimal and range sizes naturally with one-size last', () => {
  expect(sortProductSizes(['42', '38/39', '36', '40', 'Freesize'])).toEqual(['36', '38/39', '40', '42', 'Freesize'])
  expect(sortProductSizes(['10', '9.5', '9.25', '8'])).toEqual(['8', '9.25', '9.5', '10'])
})
it('shows only the opening paragraph until expanded and can collapse again', () => {
  render(<ProductDescription description={'Vải cotton mềm mại.\n\nHướng dẫn bảo quản chi tiết.'} />)
  expect(screen.queryByText(/Hướng dẫn bảo quản/)).not.toBeInTheDocument()
  const more = screen.getByRole('button', { name: 'Xem thêm' })
  expect(more).toHaveAttribute('aria-expanded', 'false')
  fireEvent.click(more)
  expect(screen.getByText(/Hướng dẫn bảo quản/)).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Thu gọn' })).toHaveAttribute('aria-expanded', 'true')
  fireEvent.click(screen.getByRole('button', { name: 'Thu gọn' }))
  expect(screen.queryByText(/Hướng dẫn bảo quản/)).not.toBeInTheDocument()
})
it('limits a single long paragraph and displays its full content on demand', () => {
  const text = 'Cotton thoáng mát, dễ phối đồ. '.repeat(30)
  render(<ProductDescription description={text} />)
  const paragraph = document.querySelector('p')!
  expect(paragraph.textContent!.length).toBeLessThanOrEqual(281)
  fireEvent.click(screen.getByRole('button', { name: 'Xem thêm' }))
  expect(paragraph.textContent).toBe(text.trim())
})
it('does not add a toggle to empty or short descriptions', () => {
  const { rerender } = render(<ProductDescription description="   " />)
  expect(screen.queryByRole('button')).not.toBeInTheDocument()
  rerender(<ProductDescription description="Mô tả ngắn." />)
  expect(screen.getByText('Mô tả ngắn.')).toBeInTheDocument()
  expect(screen.queryByRole('button')).not.toBeInTheDocument()
})
