import { useEffect, useRef, useState } from 'react'
import { ApiError } from '../api/client'
import { changeUserStatus, recomputeUser } from '../api/adminUser'
import type { AdminUserDetail } from '../types/adminUser'
import { getErrorMessage } from '../utils/errors.js'

export function useAdminUserActions(id: string, data: AdminUserDetail | null, refresh: () => Promise<unknown>) {
  const [dialog, setDialog] = useState(false)
  const [busy, setBusy] = useState(false)
  const [computing, setComputing] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const inFlight = useRef(false), active = useRef(true)
  useEffect(() => { active.current = true; return () => { active.current = false } }, [])
  async function run(kind: 'status' | 'compute', reason = '') {
    if (!data || inFlight.current) return
    inFlight.current = true; setError(''); setNotice('')
    if (kind === 'status') setBusy(true); else setComputing(true)
    try {
      const message = kind === 'status'
        ? await changeUserStatus(id, { status: data.user.status === 'BANNED' ? 'RESTORE' : 'BANNED', reason, expectedSecurityVersion: data.user.securityVersion })
            .then(user => user.status === 'BANNED' ? 'Đã khóa tài khoản và thu hồi các phiên đăng nhập.' : user.status === 'INACTIVE' ? 'Đã mở khóa; tài khoản vẫn chưa kích hoạt.' : 'Đã mở khóa. Người dùng cần đăng nhập lại.')
        : await recomputeUser(id).then(result => result.candidateCount > 0
          ? `Đã tính lại gợi ý: ${result.candidateCount} ứng viên.`
          : 'Đã tính lại; hiện chưa có ứng viên phù hợp. Người dùng có thể chưa đủ hành vi tương tác.')
      if (!active.current) return
      setDialog(false); setNotice(message); await refresh()
    } catch (cause) {
      if (!active.current) return
      setError(getErrorMessage(cause))
      if (cause instanceof ApiError && cause.code === 'USER_STATUS_CONFLICT') {
        setDialog(false); await refresh()
      }
    } finally {
      inFlight.current = false
      if (active.current) { setBusy(false); setComputing(false) }
    }
  }
  return { dialog, setDialog, busy, computing, error, notice, run }
}
