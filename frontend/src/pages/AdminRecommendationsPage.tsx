import { useCallback, useState, type FormEvent, type ReactNode } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/auth-context'
import { getRecommendationMetrics, type MetricsFilter, type MetricsReport, type MetricPoint } from '../api/recommendationMetrics'
import { useDashboardResource } from '../hooks/useDashboardResource'
import { RecommendationMetricsHelp as Help } from '../components/RecommendationMetricsHelp'

const number = (value: number) => new Intl.NumberFormat('vi-VN').format(value)
const pct = (value: number | null) => value == null ? '—' : `${new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 2 }).format(value)}%`
const time = (value: string | null) => value ? new Date(value).toLocaleString('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh' }) : '—'
const date = (value: string) => value.split('-').reverse().join('/')
const placements: Record<string, string> = {
  HOME: 'Trang chủ', PDP: 'Chi tiết sản phẩm', ADD_TO_CART: 'Hộp thoại thêm giỏ', CART: 'Giỏ hàng', CART_BESTSELLER: 'Bán chạy tại giỏ',
}
const pools: Record<string, string> = {
  PERSONALIZED: 'Cá nhân hóa', TRENDING: 'Xu hướng', CATALOG_FALLBACK: 'Thay thế từ danh mục', BESTSELLER: 'Bán chạy',
}
const fallbacks: Record<string, string> = {
  NONE: 'Không dùng nguồn thay thế', CONTEXT_AUGMENTATION: 'Bổ sung theo sản phẩm đang xem hoặc giỏ hàng',
  LEGACY_POOL_ORIGIN_UNKNOWN: 'Chưa xác định nguồn dữ liệu cũ', NO_TRENDING_POOL: 'Chưa có danh sách xu hướng',
  GUEST: 'Khách chưa đăng nhập', NO_PERSONALIZED_POOL: 'Chưa có danh sách cá nhân hóa', NO_POSITIVE_SALES: 'Chưa có sản phẩm ghi nhận lượt bán',
}
const origins: Record<string, string> = {
  POOL: 'Danh sách gợi ý gốc', CONTEXT_AUGMENTATION: 'Bổ sung theo sản phẩm đang xem hoặc giỏ hàng', SALES_RANKING: 'Xếp hạng bán chạy',
}
const translated = (labels: Record<string, string>, value: string) => labels[value] ?? 'Chưa xác định'
const impressionHelp = <>
  <p>Mỗi lượt tương ứng với một thẻ sản phẩm gợi ý được ghi nhận hiển thị. Cùng một khách hàng có thể tạo nhiều lượt ở những lần hiển thị khác nhau.</p>
  <p>Thông thường, ít nhất một nửa thẻ phải nằm trong vùng nhìn thấy liên tục một giây, ảnh đã tải, thẻ không bị hộp thoại che và thẻ trình duyệt đang được hiển thị. Nếu khách nhấn sớm hơn, hệ thống vẫn ghi nhận một lượt hiển thị.</p>
</>
const clickHelp = <>
  <p>Số lượt hiển thị có ít nhất một lần nhấn vào liên kết mở chi tiết sản phẩm. Mỗi lượt hiển thị chỉ được tính một lần có nhấn, dù khách nhấn nhiều lần.</p>
  <p>Lượt nhấn được gắn với lượt hiển thị trong kỳ và tính đến mốc chốt số liệu. Nhấn thêm vào giỏ không được tính là nhấn mở sản phẩm.</p>
</>
const ctrHelp = <>
  <p>Cách tính: số lượt hiển thị có nhấn ÷ tổng lượt hiển thị × 100%. Ví dụ: 100 lượt hiển thị có 10 lượt được nhấn thì tỷ lệ là 10%.</p>
  <p>Tỷ lệ tổng được tính từ tổng số lượt, không lấy trung bình tỷ lệ từng ngày. Không có lượt hiển thị thì hiện dấu gạch ngang.</p>
  <p>Chỉ số phản ánh tương tác, chưa chứng minh gợi ý làm tăng đơn hàng hoặc doanh thu.</p>
</>
const coverageHelp = <>
  <p>Cách tính: số khách hàng có hồ sơ sở thích đạt yêu cầu ÷ tổng khách hàng đủ điều kiện × 100%.</p>
  <p>Khách hàng đủ điều kiện phải đang hoạt động, đã xác minh thư điện tử và không có quyền quản trị. Hồ sơ phải có đủ cấu trúc dữ liệu mà hệ thống yêu cầu; điều này chưa đảm bảo hồ sơ có nhiều tín hiệu sở thích hoặc đã được cập nhật gần đây.</p>
  <p>Đây là trạng thái hiện tại, độc lập với khoảng ngày, vị trí và nguồn gợi ý đang chọn.</p>
</>

function Heading({ title, children, large = false }: { title: string; children?: ReactNode; large?: boolean }) {
  return <div className="flex items-center gap-1"><h2 className={large ? 'text-xl font-bold' : 'text-sm font-semibold text-muted'}>{title}</h2>{children && <Help title={title}>{children}</Help>}</div>
}

export function AdminRecommendationsPage() { const { userId } = useAuth(); return <Metrics key={userId} /> }

function Metrics() {
  const [filters, setFilters] = useState<MetricsFilter>({ range: '30days', minImpressions: 20 })
  const [custom, setCustom] = useState(false), [from, setFrom] = useState(''), [to, setTo] = useState(''), [min, setMin] = useState('20'), [validation, setValidation] = useState('')
  const load = useCallback(() => getRecommendationMetrics(filters), [filters]), report = useDashboardResource(load)
  function apply(event: FormEvent) {
    event.preventDefault()
    const days = (Date.parse(to) - Date.parse(from)) / 86400000 + 1, threshold = Number(min)
    if (!Number.isInteger(threshold) || threshold < 1 || threshold > 1000000 || (custom && (!Number.isFinite(days) || days < 1 || days > 366))) {
      setValidation('Chọn kỳ tối đa 366 ngày và ngưỡng mẫu từ 1 đến 1.000.000.'); return
    }
    setValidation(''); setFilters(old => ({ ...old, minImpressions: threshold, ...(custom ? { range: 'custom', from, to } : {}) }))
  }
  return <section className="mx-auto min-w-0 max-w-7xl space-y-6 px-4 py-7 sm:px-6">
    <header className="flex flex-wrap items-start justify-between gap-4">
      <div>
        <div className="flex items-center gap-2"><h1 className="text-3xl font-bold">Hiệu quả gợi ý</h1><Help title="Phạm vi đo lường">
          <p>Báo cáo ghi nhận lượt hiển thị và lượt nhấn của khách hàng đăng nhập, đang hoạt động và không có quyền quản trị. Khách chưa đăng nhập không nằm trong số liệu này.</p>
          <p>Chỉ lấy sự kiện từ nguồn đo lường thực tế; loại dữ liệu cũ và sự kiện được đánh dấu thử nghiệm. Thao tác thử bằng tài khoản khách hàng trên môi trường đo lường thực tế vẫn có thể được tính.</p>
          <p>Số liệu phản ánh tương tác và tình trạng cá nhân hóa, chưa đo số đơn hàng hoặc doanh thu do gợi ý tạo ra.</p>
        </Help></div>
        <p className="mt-2 text-sm text-muted">Theo dõi lượt hiển thị, lượt nhấn và tình trạng cá nhân hóa.</p>
      </div>
      <button disabled={report.loading} className="rounded-md border border-line bg-white px-4 py-2 text-sm disabled:opacity-50" onClick={() => void report.refresh()}>Làm mới số liệu</button>
    </header>
    <div className="rounded-lg border border-line bg-white p-4">
      <div className="flex flex-wrap gap-2" role="group" aria-label="Kỳ đo gợi ý">
        {[['today', 'Hôm nay'], ['7days', '7 ngày'], ['30days', '30 ngày']].map(([value, label]) => <button key={value} aria-pressed={!custom && filters.range === value}
          onClick={() => { setCustom(false); setValidation(''); setFilters(old => ({ ...old, range: value, from: undefined, to: undefined })) }}
          className={`rounded-md border px-4 py-2 text-sm ${!custom && filters.range === value ? 'border-primary bg-primary-soft text-primary' : 'border-line'}`}>{label}</button>)}
        <button aria-pressed={custom} className="rounded-md border border-line px-4 py-2 text-sm" onClick={() => setCustom(true)}>Tùy chọn ngày</button>
      </div>
      <form onSubmit={apply} className="mt-4 flex flex-wrap items-end gap-3">
        {custom && <>
          <label className="field m-0"><span>Từ ngày</span><input required type="date" value={from} max={to || undefined} onChange={e => setFrom(e.target.value)} /></label>
          <label className="field m-0"><span>Đến ngày</span><input required type="date" value={to} min={from || undefined} onChange={e => setTo(e.target.value)} /></label>
        </>}
        <label className="field m-0"><span>Vị trí hiển thị</span><select value={filters.placement ?? ''} onChange={e => setFilters(old => ({ ...old, placement: e.target.value || undefined }))}>
          <option value="">Tất cả vị trí</option>{Object.entries(placements).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
        </select></label>
        <label className="field m-0"><span>Nguồn gợi ý</span><select value={filters.poolSource ?? ''} onChange={e => setFilters(old => ({ ...old, poolSource: e.target.value || undefined }))}>
          <option value="">Tất cả nguồn</option>{Object.entries(pools).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
        </select></label>
        <div className="field m-0">
          <div className="flex items-center gap-1"><label htmlFor="recommendation-minimum">Lượt hiển thị tối thiểu</label><Help title="Lượt hiển thị tối thiểu">
            <p>Chỉ đưa sản phẩm đạt số lượt hiển thị này vào bảng xếp hạng. Mặc định là 20 lượt; không áp dụng ngưỡng này cho các chỉ số tổng quan và biểu đồ.</p>
            <p>Mẫu nhỏ dễ làm tỷ lệ biến động. Đạt ngưỡng chỉ giúp lọc bảng, chưa đảm bảo đủ dữ liệu để kết luận chắc chắn.</p>
          </Help></div>
          <input id="recommendation-minimum" className="max-w-40" type="number" min="1" max="1000000" value={min} onChange={e => setMin(e.target.value)} />
        </div>
        <button className="rounded-md bg-primary px-5 py-3 text-sm font-bold text-white" type="submit">Áp dụng</button>
      </form>
      {validation && <p className="notice error" role="alert">{validation}</p>}
      {report.data && <div className="mt-3 flex items-center gap-1 text-xs text-muted">
        <p>Kỳ hiển thị: {date(report.data.overview.window.from)} – {date(report.data.overview.window.to)} · {report.data.overview.placement ? translated(placements, report.data.overview.placement) : 'Mọi vị trí'} · {report.data.overview.poolSource ? translated(pools, report.data.overview.poolSource) : 'Mọi nguồn'}</p>
        <Help title="Kỳ hiển thị và thời điểm chốt"><p>Ngày báo cáo được tính theo giờ Việt Nam, từ đầu ngày bắt đầu đến hết ngày kết thúc, với dữ liệu tính đến thời điểm chốt.</p><p>Chốt số liệu: {time(report.data.overview.window.asOf)}.</p><p>Lượt nhấn được tính theo lượt hiển thị trong kỳ; lượt nhấn đến sau có thể làm số liệu kỳ cũ thay đổi khi làm mới.</p></Help>
      </div>}
    </div>
    {report.error && <p className="notice error" role="alert">{report.error} {report.data && 'Đang giữ dữ liệu cũ.'}<button className="ml-2 underline" onClick={() => void report.refresh()}>Thử lại</button></p>}
    {report.stale && <p className="notice" role="status">Dữ liệu cũ; bộ lọc mới có hiệu lực trên số liệu sau khi tải thành công.</p>}
    {report.loading && <div className="grid grid-cols-2 gap-3 lg:grid-cols-5" role="status" aria-label="Đang tải hiệu quả gợi ý">{[0, 1, 2, 3, 4].map(n => <div key={n} className="h-28 rounded-lg bg-panel motion-safe:animate-pulse" />)}</div>}
    {report.data && <MetricsContent data={report.data} min={report.data.minImpressions} />}
  </section>
}

function MetricsContent({ data, min }: { data: MetricsReport; min: number }) {
  const c = data.overview.counts, p = data.coverage
  const cards = [
    { label: 'Lượt hiển thị', value: number(c.impressions), detail: 'Lượt nhìn thấy sản phẩm', help: impressionHelp },
    { label: 'Lượt hiển thị có nhấn', value: number(c.clickedImpressions), detail: 'Tối đa một lần mỗi lượt', help: clickHelp },
    { label: 'Tỷ lệ nhấn', value: pct(c.ctr), detail: `${number(c.clickedImpressions)} / ${number(c.impressions)} lượt hiển thị`, help: ctrHelp },
    { label: 'Độ phủ hồ sơ', value: pct(p.coverage), detail: `${number(p.coveredCustomers)} / ${number(p.eligibleCustomers)} khách hàng hiện tại`, help: coverageHelp },
    { label: 'Hiển thị cá nhân hóa', value: pct(c.personalizedRate), detail: `${number(c.personalizedRenders)} / ${number(c.visibleRenders)} khối gợi ý`, help: <>
      <p>Cách tính: số lần hiển thị khối có sản phẩm cá nhân hóa được ghi nhận nhìn thấy ÷ số lần hiển thị khối có ít nhất một sản phẩm được ghi nhận nhìn thấy × 100%.</p>
      <p>Đây không phải tỷ lệ khách hàng hay tỷ lệ yêu cầu gửi đến máy chủ. Chỉ số được tính trong phạm vi bộ lọc; nếu chỉ chọn nguồn cá nhân hóa, tỷ lệ sẽ là 100% khi có dữ liệu.</p>
    </> },
  ]
  return <>
    <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-5">{cards.map(card => <article key={card.label} className="min-w-0 rounded-lg border border-line bg-white p-4">
      <Heading title={card.label}>{card.help}</Heading><p className="mt-3 text-3xl font-bold">{card.value}</p><p className="mt-3 text-xs text-muted">{card.detail}</p>
    </article>)}</div>
    <p className="text-xs text-muted">Bắt đầu ghi nhận: {time(data.overview.measurementStartedAt)} · Giờ Việt Nam</p>
    <Trend daily={data.series.daily} />
    <div className="grid gap-4 lg:grid-cols-2">
      <Breakdown title="Theo vị trí hiển thị" rows={data.series.placements} labels={placements} />
      <Breakdown title="Theo nguồn gợi ý" rows={data.series.pools} labels={pools} help={<p>Phân biệt sản phẩm được chọn theo sở thích cá nhân, xu hướng chung, xếp hạng bán chạy hoặc nguồn thay thế từ danh mục. Tỷ lệ nhấn của từng nguồn chưa chứng minh nguồn đó tốt hơn, vì vị trí và đối tượng xem có thể khác nhau.</p>} />
      <Breakdown title="Lý do dùng nguồn thay thế" rows={data.series.fallbacks} labels={fallbacks} help={<p>Cho biết vì sao hệ thống dùng nguồn khác hoặc bổ sung sản phẩm, chẳng hạn chưa có danh sách cá nhân hóa hay xu hướng. Nhóm không dùng nguồn thay thế cũng được hiển thị để đối chiếu. Đây là số liệu tương tác, không phải số lần lỗi hệ thống.</p>} />
      <Breakdown title="Nguồn bổ sung sản phẩm" rows={data.series.origins} labels={origins} help={<p>Phân biệt sản phẩm đến từ danh sách gợi ý gốc, sản phẩm được bổ sung theo sản phẩm đang xem hoặc giỏ hàng, và sản phẩm từ xếp hạng bán chạy. Nguồn bổ sung được tách riêng để tránh hiểu tất cả sản phẩm đều do cá nhân hóa chọn ra.</p>} />
    </div>
    <section className="min-w-0 rounded-lg border border-line bg-white p-5">
      <Heading title="Sản phẩm có tỷ lệ nhấn cao nhất" large><p>Xếp tối đa 20 sản phẩm theo tỷ lệ nhấn giảm dần, chỉ lấy sản phẩm đạt ngưỡng lượt hiển thị. Nếu bằng tỷ lệ, ưu tiên sản phẩm có nhiều lượt hiển thị hơn. Luôn đối chiếu số lượt vì mẫu nhỏ dễ biến động.</p></Heading>
      <p className="mt-2 text-sm text-muted">Tối đa 20 sản phẩm · ít nhất {number(min)} lượt hiển thị mỗi sản phẩm.</p>
      {!data.products.length ? <p className="mt-4 text-muted">Chưa có sản phẩm đạt ngưỡng mẫu.</p> : <div className="mt-4 overflow-x-auto"><table className="w-full min-w-[650px] text-left text-sm"><thead className="bg-panel"><tr>
        <th className="p-3">Sản phẩm</th><th className="p-3">Lượt hiển thị</th><th className="p-3">Lượt hiển thị có nhấn</th><th className="p-3">Tỷ lệ nhấn</th>
      </tr></thead><tbody>{data.products.map(product => <tr key={product.productId} className="border-b border-line"><td className="p-3">{product.slug ? <Link className="text-primary underline" to={`/products/${product.slug}`}>{product.name}</Link> : product.name}</td><td className="p-3">{number(product.impressions)}</td><td className="p-3">{number(product.clickedImpressions)}</td><td className="p-3 font-semibold">{pct(product.ctr)}</td></tr>)}</tbody></table></div>}
    </section>
    <section className="rounded-lg border border-line bg-white p-5">
      <Heading title="Tình trạng hồ sơ sở thích" large>{coverageHelp}<p>Độ mới được xác định bằng thời điểm cập nhật hồ sơ. Có hồ sơ đạt yêu cầu không đồng nghĩa hồ sơ vừa được cập nhật.</p><p>Hồ sơ cũ nhất: {time(p.oldestComputedAt)}. Mới nhất: {time(p.newestComputedAt)}. Đối soát hiện tại: {time(p.asOf)}.</p></Heading>
      <p className="mt-3 text-sm">Có hồ sơ: {number(p.coveredCustomers)}/{number(p.eligibleCustomers)} khách hàng · Cập nhật trong 24 giờ: {number(p.freshWithin24h)} hồ sơ.</p>
    </section>
  </>
}

function Breakdown({ title, rows, labels, help }: { title: string; rows: MetricPoint[]; labels: Record<string, string>; help?: ReactNode }) {
  return <section className="rounded-lg border border-line bg-white p-5">
    <Heading title={title} large>{help}</Heading>
    {!rows.length ? <p className="mt-3 text-muted">Chưa có lượt hiển thị.</p> : <ul className="mt-4 space-y-4">{rows.map(row => <li key={row.label}>
      <div className="flex flex-wrap justify-between gap-2 text-sm"><span>{translated(labels, row.label)}</span><span>{number(row.clickedImpressions)}/{number(row.impressions)} lượt có nhấn · {pct(row.ctr)}</span></div>
      <div className="mt-2 h-2 bg-panel"><div className="h-full bg-primary" style={{ width: `${row.ctr ?? 0}%` }} /></div>
    </li>)}</ul>}
  </section>
}

function Trend({ daily }: { daily: MetricPoint[] }) {
  const max = Math.max(1, ...daily.map(day => day.impressions))
  const path = daily.map((day, i) => day.ctr == null ? '' : `${i === 0 || daily[i - 1].ctr == null ? 'M' : 'L'}${20 + (i + 0.5) * 600 / daily.length},${150 - day.ctr / 100 * 130}`).join(' ')
  return <section className="rounded-lg border border-line bg-white p-5">
    <Heading title="Lượt hiển thị và tỷ lệ nhấn theo ngày" large>{ctrHelp}<p>Cột biểu thị lượt hiển thị, với mốc cao nhất là {number(max)} lượt. Đường biểu thị tỷ lệ nhấn từ 0 đến 100% và ngắt tại ngày không có lượt hiển thị. Hai đại lượng dùng thang đo riêng.</p></Heading>
    <p className="mt-2 text-sm text-muted">Cột: lượt hiển thị · Đường: tỷ lệ nhấn.</p>
    <svg className="mt-4 h-48 w-full" viewBox="0 0 640 180" role="img" aria-label="Lượt hiển thị và tỷ lệ nhấn theo ngày, bảng chi tiết bên dưới">
      <line x1="20" x2="620" y1="150" y2="150" stroke="var(--color-muted)" />
      {daily.map((day, i) => <rect key={day.label} x={20 + i * 600 / daily.length} y={150 - day.impressions / max * 130} width={Math.max(1, 600 / daily.length - 1)} height={day.impressions / max * 130} fill="var(--color-primary)"><title>{date(day.label)}: {number(day.impressions)} lượt hiển thị · Tỷ lệ nhấn {pct(day.ctr)}</title></rect>)}
      <path d={path} stroke="var(--color-accent)" strokeWidth="2" fill="none" />
      {daily.map((day, i) => day.ctr == null ? null : <circle key={day.label} cx={20 + (i + 0.5) * 600 / daily.length} cy={150 - day.ctr / 100 * 130} r="3" fill="var(--color-accent)"><title>{date(day.label)}: Tỷ lệ nhấn {pct(day.ctr)}</title></circle>)}
      <text x="20" y="174" fontSize="10">{daily[0] && date(daily[0].label)}</text><text x="620" y="174" textAnchor="end" fontSize="10">{daily.length > 0 && date(daily[daily.length - 1].label)}</text>
    </svg>
    <details><summary className="cursor-pointer text-sm font-semibold text-primary">Xem bảng số liệu theo ngày</summary><div className="mt-3 max-h-72 overflow-auto"><table className="w-full min-w-[550px] text-left text-sm"><thead className="bg-panel"><tr><th className="p-2">Ngày</th><th className="p-2">Lượt hiển thị</th><th className="p-2">Lượt hiển thị có nhấn</th><th className="p-2">Tỷ lệ nhấn</th></tr></thead><tbody>{daily.map(day => <tr key={day.label}><td className="p-2">{date(day.label)}</td><td className="p-2">{number(day.impressions)}</td><td className="p-2">{number(day.clickedImpressions)}</td><td className="p-2">{pct(day.ctr)}</td></tr>)}</tbody></table></div></details>
  </section>
}
