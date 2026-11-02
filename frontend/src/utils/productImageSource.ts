/** Only upgrade the known legacy CDN resize path; preserve the asset identity and other providers. */
export function productImageSource(source: string) {
  try {
    const url = new URL(source)
    const match = url.pathname.match(/^\/cache\/(?:([0-9]+)x[0-9]+|w([0-9]+))\/ts\/product\//)
    if (url.protocol === 'https:' && url.hostname === 'salt.tikicdn.com' && match && Number(match[1] ?? match[2]) < 1200) {
      url.pathname = url.pathname.replace(/^\/cache\/(?:\d+x\d+|w\d+)\//, '/cache/w1200/')
      return url.href
    }
  } catch { /* Local previews and non-URL sources retain their original value. */ }
  return source
}
