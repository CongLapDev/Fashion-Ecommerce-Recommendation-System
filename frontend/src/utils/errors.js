export const ERROR_MESSAGES = Object.freeze({
  CHAT_SESSION_UPGRADE_REQUIRED: 'Phiên tư vấn dùng phiên bản cũ. Bạn hãy chọn Bắt đầu lại để tiếp tục.',
  CHAT_PROVIDER_BAD_REQUEST: 'Tư vấn chưa xử lý được yêu cầu này. Bạn có thể thử lại sau.',
  CHAT_PROVIDER_AUTH: 'Dịch vụ tư vấn chưa sẵn sàng. Bạn vui lòng thử lại sau.',
  CHAT_UNAVAILABLE: 'Tư vấn đang tạm gián đoạn. Vui lòng thử lại sau.',
  CHAT_PROVIDER_RATE_LIMIT: 'Dịch vụ AI đang đạt giới hạn lượt gọi. Vui lòng chờ rồi thử lại.',
  CHAT_PROVIDER_UNAVAILABLE: 'Dịch vụ AI chưa xử lý được yêu cầu lúc này. Vui lòng thử lại sau.',
  CHAT_TIMEOUT: 'Tư vấn phản hồi quá chậm. Bạn có thể thử lại sau.',
  CHAT_BUSY: 'Yêu cầu trước đang được xử lý. Vui lòng chờ một chút.',
  CHAT_RATE_LIMIT: 'Bạn đã gửi nhiều yêu cầu. Vui lòng thử lại sau.',
  CHAT_SESSION_EXPIRED: 'Phiên tư vấn đã hết hạn. Vui lòng chọn Bắt đầu lại.',
  CHAT_INVALID_RESPONSE: 'Chưa nhận được câu trả lời hoàn chỉnh. Bạn có thể thử lại.',
  CHAT_TURN_CONFLICT: 'Yêu cầu này không khớp với lượt tư vấn trước. Vui lòng bắt đầu lại.',
  CHAT_SESSION_LIMIT: 'Phiên tư vấn đã đạt giới hạn. Vui lòng bắt đầu lại.',
  CHAT_CANCELLED: 'Đã dừng chờ tư vấn. Bạn có thể thử lại hoặc gửi câu hỏi mới.',
  CHAT_REFERENCE_AMBIGUOUS: 'Bạn đang nhắc đến mẫu nào? Vui lòng nói rõ tên hoặc vị trí sản phẩm trong các lựa chọn vừa xem.',
  CART_STORAGE_FAILED: 'Không lưu được giỏ hàng. Vui lòng kiểm tra quyền lưu trữ của trình duyệt và thử lại.',
  CART_QUANTITY_LIMIT: 'Biến thể này đã đạt giới hạn 10 sản phẩm trong giỏ hàng.',
  CART_MUTATION_PENDING: 'Giỏ hàng đang được cập nhật. Vui lòng chờ thao tác hoàn tất.',
  CART_IDENTITY_CHANGED: 'Tài khoản đã thay đổi. Vui lòng kiểm tra lại giỏ hàng.',
  RETURN_NOT_FOUND: 'Không tìm thấy yêu cầu hoàn hàng.',
  RETURN_NOT_ELIGIBLE: 'Đơn hàng chưa đủ điều kiện hoàn hàng. Đơn phải được giao và thanh toán.',
  RETURN_ALREADY_EXISTS: 'Đơn hàng đã có yêu cầu hoàn hàng. Vui lòng xem trạng thái xử lý.',
  RETURN_WINDOW_EXPIRED: 'Đơn hàng đã quá thời hạn yêu cầu hoàn hàng 7 ngày kể từ ngày giao.',
  RETURN_DELIVERY_HISTORY_MISSING: 'Chưa xác định được ngày giao hàng. Vui lòng liên hệ cửa hàng để được hỗ trợ.',
  RETURN_ALREADY_DECIDED: 'Yêu cầu đã được xử lý ở nơi khác. Vui lòng kiểm tra dữ liệu mới nhất.',
  RETURN_VERSION_CONFLICT: 'Yêu cầu vừa được Admin khác cập nhật. Vui lòng kiểm tra dữ liệu mới nhất.',
  RETURN_STOCK_REFERENCE_MISSING: 'Không thể hoàn kho vì thiếu dữ liệu biến thể. Yêu cầu chưa được chấp nhận, vui lòng kiểm tra lại.',
  RETURN_COUPON_REFERENCE_MISSING: 'Không tìm thấy mã ưu đãi gốc. Yêu cầu chưa được chấp nhận, vui lòng kiểm tra lại.',
  RETURN_COUPON_USAGE_CONFLICT: 'Lượt sử dụng mã ưu đãi không khớp. Yêu cầu chưa được chấp nhận, vui lòng kiểm tra lại.',
  RETURN_RECEIPT_MISMATCH: 'Dữ liệu hoàn hàng không khớp với lần xử lý trước. Vui lòng tải lại.',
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
  AUTH_REFRESH_UNAVAILABLE: 'Hệ thống tạm thời chưa thể khôi phục phiên đăng nhập, vui lòng thử lại',
  NETWORK_UNAVAILABLE: 'Không thể kết nối đến hệ thống, vui lòng kiểm tra mạng và thử lại',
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
  COUPON_NOT_FOUND: 'Không tìm thấy coupon',
  COUPON_CODE_EXISTS: 'Mã coupon đã tồn tại',
  COUPON_VERSION_REQUIRED: 'Thiếu phiên bản coupon cần cập nhật',
  COUPON_VERSION_CONFLICT: 'Coupon vừa được cập nhật ở nơi khác. Danh sách mới nhất đã được tải lại.',
  COUPON_CATEGORY_NOT_FOUND: 'Danh mục áp dụng không tồn tại',
  COUPON_INVALID_PERIOD: 'Thời gian hiệu lực của coupon không hợp lệ',
  COUPON_INVALID_VALUE: 'Giá trị coupon không hợp lệ',
  COUPON_MAX_USES_BELOW_USED_COUNT: 'Số lượt tối đa không được nhỏ hơn số lượt đã sử dụng',
  COUPON_INVALID: 'Mã coupon không hợp lệ',
  COUPON_INACTIVE: 'Coupon đang bị tắt',
  COUPON_NOT_STARTED: 'Coupon chưa đến thời gian sử dụng',
  COUPON_EXPIRED: 'Coupon đã hết hạn',
  COUPON_USAGE_LIMIT_REACHED: 'Coupon đã hết lượt sử dụng',
  COUPON_MIN_ORDER_NOT_MET: 'Đơn hàng chưa đạt giá trị tối thiểu của coupon',
  COUPON_NOT_APPLICABLE: 'Coupon không áp dụng cho các sản phẩm này',
  COUPON_ITEM_UNAVAILABLE: 'Có sản phẩm không còn đủ điều kiện áp dụng coupon',
  COUPON_INVALID_ITEMS: 'Danh sách sản phẩm áp dụng coupon không hợp lệ',
  ADDRESS_NOT_FOUND: 'Không tìm thấy địa chỉ giao hàng của bạn',
  USER_NOT_FOUND: 'Không tìm thấy tài khoản khách hàng',
  CART_EMPTY: 'Giỏ hàng đang trống',
  CART_CHANGED: 'Giỏ hàng vừa thay đổi, vui lòng kiểm tra lại',
  RESERVATION_CONFLICT: 'Số lượng hàng giữ trước không hợp lệ, vui lòng thử lại',
  ORDER_NOT_FOUND: 'Không tìm thấy đơn hàng',
  ORDER_NUMBER_EXHAUSTED: 'Hệ thống đã đạt giới hạn số đơn trong ngày, vui lòng thử lại sau',
  INVALID_STATUS_TRANSITION: 'Trạng thái hiện tại không cho phép thao tác này',
  PAYMENT_INVALID_REQUEST: 'Thông tin thanh toán không hợp lệ',
  PAYMENT_ORDER_NOT_FOUND: 'Không tìm thấy đơn hàng cần thanh toán',
  PAYMENT_ATTEMPT_NOT_FOUND: 'Không tìm thấy phiên thanh toán',
  PAYMENT_NOT_FOUND: 'Không tìm thấy giao dịch thanh toán',
  PAYMENT_AMOUNT_MISMATCH: 'Số tiền thanh toán không khớp với đơn hàng',
  PAYMENT_PROVIDER_UNAVAILABLE: 'Cổng thanh toán đang tạm gián đoạn, giỏ hàng của bạn đã được khôi phục',
  ZALOPAY_CREATE_FAILED: 'ZaloPay không thể tạo phiên thanh toán, giỏ hàng của bạn đã được khôi phục',
  ZALOPAY_EMPTY_RESPONSE: 'ZaloPay không trả về kết quả hợp lệ, giỏ hàng của bạn đã được khôi phục',
  ZALOPAY_NOT_CONFIGURED: 'ZaloPay chưa được cấu hình, giỏ hàng của bạn đã được khôi phục',
  ZALOPAY_UNAVAILABLE: 'ZaloPay đang tạm gián đoạn, giỏ hàng của bạn đã được khôi phục',
  VALIDATION_ERROR: 'Thông tin nhập vào chưa hợp lệ, vui lòng kiểm tra lại',
  DASHBOARD_INVALID_RANGE: 'Kỳ báo cáo không hợp lệ: chọn tối đa 366 ngày và không vượt quá hôm nay.',
  ADMIN_SELF_BAN: 'Bạn không thể tự khóa tài khoản đang sử dụng.',
  LAST_ACTIVE_ADMIN: 'Không thể khóa Admin hoạt động cuối cùng.',
  USER_NOT_FOUND: 'Không tìm thấy người dùng.',
  USER_STATUS_CONFLICT: 'Trạng thái tài khoản vừa thay đổi. Dữ liệu mới nhất đã được yêu cầu tải lại.',
  RECOMPUTE_IN_PROGRESS: 'Người dùng này đang được tính gợi ý. Vui lòng làm mới và thử lại sau.',
  RECOMPUTE_UNAVAILABLE: 'Dịch vụ tính gợi ý đang gián đoạn. Vui lòng thử lại sau.',
  RESOURCE_CONFLICT: 'Dữ liệu vừa thay đổi hoặc đã tồn tại, vui lòng tải lại và thử lại',
  INTERNAL_ERROR: 'Hệ thống đang gặp sự cố, vui lòng thử lại sau',
  INVALID_CHECKSUM: 'Không thể xác thực thông tin giao dịch từ ZaloPay',
  TRANSACTION_NOT_FOUND: 'Không tìm thấy giao dịch thanh toán tương ứng',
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
