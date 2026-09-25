export const ERROR_MESSAGES = Object.freeze({
  INVALID_CREDENTIALS: 'Sai tài khoản hoặc mật khẩu',
  EMAIL_NOT_VERIFIED: 'Email chưa được xác thực, vui lòng kiểm tra hộp thư',
  ACCOUNT_UNAVAILABLE: 'Tài khoản đã bị khoá',
  LOGIN_TEMPORARILY_LOCKED:
    'Đăng nhập bị tạm khoá do sai quá nhiều lần, thử lại sau 15 phút',
  EMAIL_ALREADY_EXISTS: 'Email này đã được đăng ký',
  USERNAME_ALREADY_EXISTS: 'Tên đăng nhập đã tồn tại',
  INVALID_OR_EXPIRED_TOKEN: 'Liên kết không hợp lệ hoặc đã hết hạn',
  INVALID_REFRESH_TOKEN: 'Phiên đăng nhập hết hạn, vui lòng đăng nhập lại',
  INVALID_GOOGLE_TOKEN: 'Đăng nhập Google thất bại, vui lòng thử lại',
  TOO_MANY_REQUESTS: 'Quá nhiều yêu cầu, vui lòng thử lại sau',
  FORBIDDEN: 'Bạn không có quyền thực hiện thao tác này',
})

const FALLBACK_MESSAGE = 'Đã có lỗi xảy ra, vui lòng thử lại'

export function getErrorMessage(error) {
  const errorCode =
    error?.response?.data?.errorCode ??
    error?.errorCode ??
    error?.code ??
    error?.response?.data?.error?.code

  return ERROR_MESSAGES[errorCode] ?? FALLBACK_MESSAGE
}

export function getFieldErrors(error) {
  const fieldErrors =
    error?.response?.data?.fieldErrors ??
    error?.response?.data?.errors ??
    error?.fieldErrors

  if (!Array.isArray(fieldErrors)) return {}

  return fieldErrors.reduce((result, fieldError) => {
    const fieldName = fieldError?.field ?? fieldError?.fieldName ?? fieldError?.name
    const message = fieldError?.message ?? fieldError?.defaultMessage

    if (fieldName && message && result[fieldName] === undefined) {
      result[fieldName] = message
    }

    return result
  }, {})
}
