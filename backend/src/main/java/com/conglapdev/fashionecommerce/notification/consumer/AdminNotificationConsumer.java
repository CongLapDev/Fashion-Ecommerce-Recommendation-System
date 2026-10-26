package com.conglapdev.fashionecommerce.notification.consumer;

import com.conglapdev.fashionecommerce.notification.entity.AdminNotification.Type;
import com.conglapdev.fashionecommerce.notification.service.AdminNotificationService;
import com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig;
import com.conglapdev.fashionecommerce.shared.messaging.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdminNotificationConsumer {
    private final ObjectMapper mapper;
    private final AdminNotificationService notifications;
    public AdminNotificationConsumer(ObjectMapper mapper, AdminNotificationService notifications) {
        this.mapper = mapper; this.notifications = notifications;
    }

    // AUTO ack occurs after this proxied transactional invocation commits, including recipient inserts.
    @Transactional
    @RabbitListener(queues = RabbitMQConfig.ADMIN_NOTIFICATION_QUEUE, containerFactory = "adminNotificationRabbitListenerContainerFactory")
    public void onEvent(Message message) {
        String key = message.getMessageProperties().getReceivedRoutingKey();
        if (key == null) throw new IllegalArgumentException("Missing admin notification routing key");
        try {
            switch (key) {
                case RabbitMQConfig.RK_ORDER_CREATED -> {
                    var m = read(message, OrderCreatedMessage.class);
                    if ("COD".equals(m.paymentMethod())) notifications.create(Type.ORDER_NEEDS_ACTION,
                            "Đơn hàng COD chờ xác nhận", "Đơn " + m.orderNumber() + " đã được đặt thành công.",
                            "ORDER", m.orderId(), "ORDER_COD_" + m.orderId());
                }
                case RabbitMQConfig.RK_PAYMENT_COMPLETED -> {
                    var m = read(message, PaymentCompletedMessage.class);
                    if ("ZALOPAY".equals(m.method())) notifications.create(Type.ORDER_NEEDS_ACTION,
                            "Đơn hàng đã thanh toán", "Đơn " + (m.order() == null ? m.orderId() : m.order().orderNumber()) + " đã thanh toán và cần xử lý.",
                            "ORDER", m.orderId(), "ORDER_PAID_" + m.orderId());
                }
                case RabbitMQConfig.RK_RETURN_REQUESTED -> {
                    var m = read(message, ReturnRequestedMessage.class);
                    notifications.create(Type.RETURN_REQUESTED, "Yêu cầu hoàn hàng mới", "Đơn " + m.orderNumber() + " có yêu cầu hoàn hàng cần thẩm định.",
                            "RETURN", m.returnId(), "RETURN_" + m.returnId());
                }
                case RabbitMQConfig.RK_REVIEW_CREATED -> {
                    var m = read(message, ReviewCreatedMessage.class);
                    notifications.create(Type.REVIEW_PENDING, "Đánh giá mới chờ duyệt", "Có đánh giá " + m.rating() + " sao đang chờ duyệt.",
                            "REVIEW", m.reviewId(), "REVIEW_" + m.reviewId());
                }
                case RabbitMQConfig.RK_LOW_STOCK_ALERT -> {
                    var m = read(message, LowStockAlertMessage.class);
                    String state = m.availableQuantity() == 0 ? "OUT" : "LOW";
                    notifications.create(Type.LOW_STOCK_ALERT, m.availableQuantity() == 0 ? "Biến thể hết hàng khả dụng" : "Tồn kho khả dụng thấp",
                            "Biến thể " + m.variantId() + " còn " + m.availableQuantity() + ", ngưỡng cảnh báo " + m.reorderThreshold() + ".",
                            "INVENTORY", m.variantId(), "LOW_STOCK_" + m.variantId() + "_" + state + "_" + m.eventId());
                }
                default -> throw new IllegalArgumentException("Unsupported admin notification routing key");
            }
        } catch (IOException exception) {
            throw new IllegalArgumentException("Invalid admin notification event", exception);
        }
    }

    private <T> T read(Message message, Class<T> type) throws IOException {
        Object typeId = message.getMessageProperties().getHeaders().get("__TypeId__");
        if (typeId != null && !type.getName().equals(typeId.toString())) throw new IllegalArgumentException("Event type does not match routing key");
        // Explicit allowlist; never load a Java class named by an untrusted message header.
        return mapper.readValue(message.getBody(), type);
    }
}
