import { useRef, useEffect, type ReactNode } from 'react';

interface MarqueeRowProps {
  /** Nội dung 1 lần lặp — component tự duplicate để loop mượt */
  children: ReactNode;
  /** Giây/vòng lặp (default 50s) */
  duration?: number;
  /** Dừng khi hover (default true) */
  pauseOnHover?: boolean;
  /** Thêm className vào wrapper ngoài */
  className?: string;
  /** Khoảng cách giữa các item (CSS value, default "3rem") */
  gap?: string;
  /** Chiều di chuyển (default ltr = phải sang trái) */
  direction?: 'ltr' | 'rtl';
}

/**
 * MarqueeRow — dải chạy ngang liên tục.
 *
 * Kỹ thuật: translateX animation (KHÔNG dùng margin/left) → GPU compositing.
 * Nội dung được duplicate 2 lần để loop không có khoảng trống.
 * Dừng hoàn toàn khi hover (CSS animation-play-state).
 */
export function MarqueeRow({
  children,
  duration = 50,
  pauseOnHover = true,
  className = '',
  gap = '3rem',
  direction = 'ltr',
}: MarqueeRowProps) {
  const trackRef = useRef<HTMLDivElement>(null);

  // Đảm bảo custom property được set đúng trên element
  useEffect(() => {
    const el = trackRef.current;
    if (!el) return;
    el.style.setProperty('--marquee-duration', `${duration}s`);
    el.style.setProperty('--marquee-gap', gap);
    el.style.setProperty(
      '--marquee-direction',
      direction === 'rtl' ? 'reverse' : 'normal'
    );
  }, [duration, gap, direction]);

  return (
    <div
      className={`marquee-row-outer ${pauseOnHover ? 'marquee-pause-on-hover' : ''} ${className}`}
      aria-hidden="true"
    >
      {/* Track chứa 2 bản copy để loop mượt */}
      <div ref={trackRef} className="marquee-row-track">
        <div className="marquee-row-content">{children}</div>
        <div className="marquee-row-content" aria-hidden="true">{children}</div>
      </div>
    </div>
  );
}
