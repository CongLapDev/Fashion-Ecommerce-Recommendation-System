package com.conglapdev.fashionecommerce.order.service;

import com.conglapdev.fashionecommerce.cart.service.CartService;
import com.conglapdev.fashionecommerce.cart.service.CheckoutCart;
import com.conglapdev.fashionecommerce.catalog.service.CartCatalogReader;
import com.conglapdev.fashionecommerce.catalog.service.CartVariantItem;
import com.conglapdev.fashionecommerce.inventory.service.InventoryFacade;
import com.conglapdev.fashionecommerce.inventory.service.StockRequest;
import com.conglapdev.fashionecommerce.order.domain.OrderStateMachine;
import com.conglapdev.fashionecommerce.order.domain.OrderStatus;
import com.conglapdev.fashionecommerce.order.domain.PaymentMethod;
import com.conglapdev.fashionecommerce.order.domain.ShippingMethod;
import com.conglapdev.fashionecommerce.order.dto.CheckoutRequest;
import com.conglapdev.fashionecommerce.order.entity.Order;
import com.conglapdev.fashionecommerce.order.entity.OrderItemSnapshot;
import com.conglapdev.fashionecommerce.order.entity.ShippingAddressSnapshot;
import com.conglapdev.fashionecommerce.order.repository.OrderNumberRepository;
import com.conglapdev.fashionecommerce.order.repository.OrderRepository;
import com.conglapdev.fashionecommerce.payment.service.PaymentLine;
import com.conglapdev.fashionecommerce.promotion.dto.CouponLineRequest;
import com.conglapdev.fashionecommerce.promotion.dto.CouponValidationRequest;
import com.conglapdev.fashionecommerce.promotion.service.PromotionService;
import com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.messaging.OrderCreatedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.OrderStatusChangedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.RabbitMQProducer;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import com.conglapdev.fashionecommerce.user.entity.Address;
import com.conglapdev.fashionecommerce.user.repository.AddressRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderCheckoutTransaction {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter ORDER_DATE = DateTimeFormatter.BASIC_ISO_DATE;
    private static final BigDecimal STANDARD_FEE = new BigDecimal("30000.00");
    private static final BigDecimal EXPRESS_FEE = new BigDecimal("50000.00");
    private static final BigDecimal FREE_SHIPPING_THRESHOLD = new BigDecimal("500000.00");

    private final CartService carts;
    private final CartCatalogReader catalog;
    private final InventoryFacade inventory;
    private final PromotionService promotions;
    private final AddressRepository addresses;
    private final UserReadPort users;
    private final OrderRepository orders;
    private final OrderNumberRepository numbers;
    private final OrderStateMachine stateMachine;
    private final RabbitMQProducer events;
    private final Clock clock;

    public OrderCheckoutTransaction(CartService carts, CartCatalogReader catalog, InventoryFacade inventory,
            PromotionService promotions, AddressRepository addresses, UserReadPort users,
            OrderRepository orders, OrderNumberRepository numbers, OrderStateMachine stateMachine,
            RabbitMQProducer events, Clock clock) {
        this.carts = carts;
        this.catalog = catalog;
        this.inventory = inventory;
        this.promotions = promotions;
        this.addresses = addresses;
        this.users = users;
        this.orders = orders;
        this.numbers = numbers;
        this.stateMachine = stateMachine;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PlacedOrder create(UUID userId, CheckoutRequest request) {
        CheckoutCart cart = carts.lockForCheckout(userId);
        Address address = addresses.findByIdAndUserId(request.addressId(), userId).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "ADDRESS_NOT_FOUND", "Address was not found"));
        String email = users.findById(userId).map(UserReadPort.UserSnapshot::email).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User was not found"));

        List<OrderItemSnapshot> snapshots = catalogSnapshots(cart);
        List<StockRequest> stock = snapshots.stream()
                .map(item -> new StockRequest(item.variantId(), item.quantity())).toList();
        inventory.reserveAll(stock);

        BigDecimal subtotal = money(snapshots.stream().map(OrderItemSnapshot::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        String couponCode = normalizeCoupon(request.couponCode());
        BigDecimal discount = consumeCoupon(couponCode, snapshots);
        BigDecimal shippingFee = shippingFee(request.shippingMethod(), subtotal);
        BigDecimal total = money(subtotal.subtract(discount).add(shippingFee));
        Instant now = clock.instant();

        Order order = new Order(nextOrderNumber(now), userId, addressSnapshot(address), request.shippingMethod(),
                subtotal, shippingFee, discount, total, request.paymentMethod(), couponCode,
                normalizeText(request.notes()), now);
        snapshots.forEach(order::addItem);
        order.addHistory(OrderStatus.PENDING, "Order placed", userId, now);
        if (request.paymentMethod() == PaymentMethod.COD) {
            order.changeStatus(stateMachine.paymentConfirmation(order.getStatus()));
            order.addHistory(OrderStatus.CONFIRMED, "COD order confirmed", userId, now);
        }
        orders.saveAndFlush(order);
        carts.clearForCheckout(userId);
        events.publish(RabbitMQConfig.RK_ORDER_CREATED,
                new OrderCreatedMessage(order.getId(), userId, email, total, now));
        if (request.paymentMethod() == PaymentMethod.COD) {
            events.publish(RabbitMQConfig.RK_ORDER_STATUS_CHANGED,
                    new OrderStatusChangedMessage(order.getId(), userId, email,
                            OrderStatus.PENDING.name(), OrderStatus.CONFIRMED.name(), now));
        }
        return placed(order, email, snapshots, cart);
    }

    private List<OrderItemSnapshot> catalogSnapshots(CheckoutCart cart) {
        List<OrderItemSnapshot> snapshots = new ArrayList<>();
        for (var cartItem : cart.items()) {
            CartVariantItem variant = catalog.findVariant(cartItem.variantId()).orElseThrow(() ->
                    new AppException(HttpStatus.CONFLICT, "CATALOG_VARIANT_NOT_FOUND",
                            "Product variant was not found"));
            if (!variant.active()) {
                throw new AppException(HttpStatus.CONFLICT, "CART_VARIANT_UNAVAILABLE",
                        "Product variant is unavailable");
            }
            snapshots.add(new OrderItemSnapshot(variant.variantId(), variant.productName(), variant.sku(),
                    variant.size(), variant.color(), variant.imageUrl(), money(variant.price()), cartItem.quantity()));
        }
        return List.copyOf(snapshots);
    }

    private BigDecimal consumeCoupon(String code, List<OrderItemSnapshot> items) {
        if (code == null) return BigDecimal.ZERO.setScale(2);
        var lines = items.stream().map(item -> new CouponLineRequest(item.variantId(), item.quantity())).toList();
        return money(promotions.consume(new CouponValidationRequest(code, lines)).discountAmount());
    }

    private String nextOrderNumber(Instant now) {
        var date = now.atZone(VIETNAM).toLocalDate();
        return "FS-" + ORDER_DATE.format(date) + "-" + String.format(Locale.ROOT, "%05d", numbers.next(date));
    }

    private static BigDecimal shippingFee(ShippingMethod method, BigDecimal subtotal) {
        if (method == ShippingMethod.EXPRESS) return EXPRESS_FEE;
        return subtotal.compareTo(FREE_SHIPPING_THRESHOLD) >= 0 ? BigDecimal.ZERO.setScale(2) : STANDARD_FEE;
    }

    private static ShippingAddressSnapshot addressSnapshot(Address address) {
        return new ShippingAddressSnapshot(address.getFullName(), address.getPhone(), address.getProvince(),
                address.getDistrict(), address.getWard(), address.getStreet());
    }

    private static PlacedOrder placed(Order order, String email, List<OrderItemSnapshot> snapshots, CheckoutCart cart) {
        List<PaymentLine> lines = snapshots.stream().map(item -> new PaymentLine(
                item.sku(), item.productName(), item.quantity(), item.unitPrice().longValueExact())).toList();
        return new PlacedOrder(order.getId(), order.getUserId(), order.getOrderNumber(), order.getStatus(),
                order.getPaymentStatus(), order.getPaymentMethod(), order.getTotalAmount(), email,
                lines, cart.items());
    }

    private static String normalizeCoupon(String value) {
        return value == null || value.isBlank() ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    private static String normalizeText(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static BigDecimal money(BigDecimal value) { return value.setScale(2, RoundingMode.HALF_UP); }
}
