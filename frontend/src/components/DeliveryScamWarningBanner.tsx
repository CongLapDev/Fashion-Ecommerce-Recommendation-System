export function DeliveryScamWarningBanner() {
  return <aside aria-label="Cảnh báo lừa đảo giao hàng" className="mb-8 flex items-center gap-4 border-2 border-red-600 bg-white px-4 py-5 text-black sm:mb-10 sm:gap-7 sm:px-8 sm:py-6">
    <svg viewBox="0 0 120 110" className="h-auto w-14 shrink-0 text-red-600 sm:w-24" aria-hidden="true">
      <path d="M49 14Q60-3 71 14l42 73q9 16-10 16H17Q-2 103 7 87Z" fill="none" stroke="currentColor" strokeWidth="7" strokeLinejoin="round" />
      <path d="M60 35v33" fill="none" stroke="currentColor" strokeWidth="8" strokeLinecap="round" /><circle cx="60" cy="84" r="5" fill="currentColor" />
    </svg>
    <div className="min-w-0"><h2 className="text-2xl font-bold leading-tight text-red-600 sm:text-4xl">CẢNH BÁO</h2>
      <p className="mt-1 text-lg font-bold leading-snug sm:text-2xl">LỪA ĐẢO GIAO HÀNG</p>
      <p className="mt-3 text-sm leading-relaxed sm:text-base"><strong>TUYỆT ĐỐI KHÔNG</strong> chuyển khoản vào tài khoản lạ hoặc tài khoản cá nhân. Chỉ thanh toán tiền mặt khi trực tiếp nhận hàng.</p>
    </div>
  </aside>
}
