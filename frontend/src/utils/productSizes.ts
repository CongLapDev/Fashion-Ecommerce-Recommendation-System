const natural = new Intl.Collator('vi', { numeric: true, sensitivity: 'base' })

function clothingRank(size: string): number | undefined {
  const value = size.trim().toUpperCase().replace(/\s/g, '')
  if (value === 'S') return 0
  if (value === 'M') return 1
  if (value === 'L') return 2
  const repeated = /^(X+)(S|L)$/.exec(value)
  const numbered = /^(\d+)X(S|L)$/.exec(value)
  if (!repeated && !numbered) return undefined
  const count = repeated ? repeated[1].length : Number(numbered![1])
  const end = repeated ? repeated[2] : numbered![2]
  return end === 'S' ? -count : 2 + count
}

/** Keep API labels intact so selecting a sorted size still resolves the original variant. */
export function sortProductSizes(sizes: string[]): string[] {
  return [...new Set(sizes)].sort((a, b) => {
    const ar = clothingRank(a), br = clothingRank(b)
    if (ar !== undefined && br !== undefined) return ar - br || natural.compare(a, b)
    if (ar !== undefined) return -1
    if (br !== undefined) return 1
    const an = /^\d+(?:[.,]\d+)?/.exec(a.trim()), bn = /^\d+(?:[.,]\d+)?/.exec(b.trim())
    if (an && bn) return Number(an[0].replace(',', '.')) - Number(bn[0].replace(',', '.')) || natural.compare(a, b)
    if (an) return -1
    if (bn) return 1
    return natural.compare(a, b)
  })
}
