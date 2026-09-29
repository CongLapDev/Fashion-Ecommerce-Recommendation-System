export const ERROR_MESSAGES = Object.freeze({
  INVENTORY_NOT_FOUND: 'Không tìm thấy dữ liệu tồn kho cho SKU này',
  INVENTORY_VERSION_CONFLICT:
    'Tồn kho vừa được cập nhật ở nơi khác. Dữ liệu mới nhất đã được tải lại, vui lòng kiểm tra và thử lại.',
  QUANTITY_BELOW_RESERVED: 'Tổng tồn không được nhỏ hơn số lượng đã giữ',
  INVENTORY_LOCK_TIMEOUT: 'Tồn kho đang được xử lý, vui lòng thử lại sau',
  INVENTORY_NON_NEGATIVE_INTEGER_REQUIRED: 'Tổng tồn và ngưỡng cảnh báo phải là số nguyên không âm',
  CART_ITEM_NOT_FOUND: 'Không tìm thấy sản phẩm này trong giỏ hàng',
  CART_VARIANT_UNAVAILABLE: 'Biến thể này hiện không còn bán',
  INSUFFICIENT_STOCK: 'Số lượng yêu cầu vượt quá tồn kho khả dụng',
  WISHLIST_ITEM_NOT_FOUND: 'Không tìm thấy sản phẩm trong danh sách yêu thích',
  WISHLIST_ITEM_EXISTS: 'Sản phẩm đã có trong danh sách yêu thích',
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
  CATALOG_PRODUCT_NOT_FOUND: 'Không tìm thấy sản phẩm',
  CATALOG_CATEGORY_NOT_FOUND: 'Không tìm thấy danh mục',
  CATALOG_BRAND_NOT_FOUND: 'Không tìm thấy thương hiệu',
  CATALOG_VARIANT_NOT_FOUND: 'Không tìm thấy phiên bản sản phẩm',
  CATALOG_IMAGE_NOT_FOUND: 'Không tìm thấy ảnh sản phẩm',
  CATEGORY_SLUG_EXISTS: 'Đường dẫn danh mục đã tồn tại',
  BRAND_ALREADY_EXISTS: 'Thương hiệu đã tồn tại',
  TAG_ALREADY_EXISTS: 'Nhãn sản phẩm đã tồn tại',
  PRODUCT_SLUG_EXISTS: 'Đường dẫn sản phẩm đã tồn tại',
  VARIANT_SKU_EXISTS: 'Mã SKU đã tồn tại',
  INVALID_PRODUCT_IMAGE: 'Tệp ảnh không hợp lệ',
  PRODUCT_IMAGE_TOO_LARGE: 'Ảnh sản phẩm không được vượt quá 8 MB',
  CLOUDINARY_UPLOAD_FAILED: 'Tải ảnh lên thất bại, vui lòng thử lại',
  CLOUDINARY_DELETE_FAILED: 'Xóa ảnh thất bại, vui lòng thử lại',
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
