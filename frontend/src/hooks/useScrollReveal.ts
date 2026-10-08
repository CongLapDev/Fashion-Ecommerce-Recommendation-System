import { useCallback, useRef } from 'react';

/**
 * useScrollReveal — trả về callback ref (không phải RefObject).
 *
 * Lý do dùng callback ref:
 * · RefObject + useEffect chỉ chạy 1 lần khi mount → không bắt được
 *   phần tử render muộn (ví dụ: conditional render sau khi API trả về).
 * · Callback ref gọi mỗi khi phần tử được mount/unmount → luôn đính
 *   IntersectionObserver đúng lúc, kể cả sau data load.
 *
 * Khi phần tử vào viewport, thêm class `is-visible`.
 * CSS xử lý transition (opacity + translateY).
 */
export function useScrollReveal<T extends HTMLElement = HTMLElement>(
  threshold = 0.15
) {
  const observerRef = useRef<IntersectionObserver | null>(null);

  const ref = useCallback(
    (el: T | null) => {
      // Ngắt kết nối observer cũ (nếu có) khi element unmount
      if (observerRef.current) {
        observerRef.current.disconnect();
        observerRef.current = null;
      }

      if (!el) return;

      observerRef.current = new IntersectionObserver(
        ([entry]) => {
          if (entry.isIntersecting) {
            el.classList.add('is-visible');
            observerRef.current?.disconnect();
            observerRef.current = null;
          }
        },
        { threshold }
      );

      observerRef.current.observe(el);
    },
    [threshold]
  );

  return ref;
}
