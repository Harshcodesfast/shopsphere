
package com.ecommerce.order.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.ecommerce.order.client.ProductServiceClient;
import com.ecommerce.order.client.dto.ProductResponse;
import com.ecommerce.order.config.RazorpayConfig;
import com.ecommerce.order.dto.request.CreatePaymentRequest;
import com.ecommerce.order.dto.request.OrderItemRequest;
import com.ecommerce.order.dto.response.CreatePaymentResponse;
import com.ecommerce.order.entity.CheckoutSession;
import com.ecommerce.order.entity.CheckoutSessionItem;
import com.ecommerce.order.enums.PaymentStatus;
import com.ecommerce.order.repository.CheckoutSessionRepository;
import com.ecommerce.order.service.CheckoutService;
import com.ecommerce.order.service.PaymentService;
import com.razorpay.RazorpayException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CheckoutServiceImpl implements CheckoutService {

    private final ProductServiceClient productServiceClient;
    private final PaymentService paymentService;
    private final CheckoutSessionRepository checkoutSessionRepository;
    private final RazorpayConfig razorpayConfig;

    @Override
    public CreatePaymentResponse createCheckout(
            CreatePaymentRequest request,
            Long userId,
            String accessToken) {

        // Consolidate duplicate product IDs
        Map<Long, Integer> quantities = new HashMap<>();

        for (OrderItemRequest item : request.items()) {
            quantities.merge(
                    item.productId(),
                    item.quantity(),
                    Math::addExact
            );
        }

        // Fetch products and calculate the total
        Map<Long, ProductResponse> products = new HashMap<>();

        BigDecimal totalAmount = BigDecimal.ZERO;

        for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {

            ProductResponse product =
                    productServiceClient.getProductById(
                            entry.getKey(),
                            accessToken
                    );

            Integer quantity = entry.getValue();

            if (product == null) {
                throw new IllegalArgumentException(
                        "Product not found: " + entry.getKey()
                );
            }

            if (!Boolean.TRUE.equals(product.available())
                    || product.stockQuantity() == null
                    || product.stockQuantity() < quantity) {

                throw new IllegalArgumentException(
                        "Product unavailable or insufficient stock: "
                                + product.name()
                );
            }

            if (product.price() == null
                    || product.price().compareTo(BigDecimal.ZERO) <= 0) {

                throw new IllegalArgumentException(
                        "Invalid product price: " + product.name()
                );
            }

            products.put(product.id(), product);

            BigDecimal subtotal = product.price()
                    .multiply(BigDecimal.valueOf(quantity));

            totalAmount = totalAmount.add(subtotal);
        }

        // Convert INR to paise
        long amountInPaise = totalAmount
                .setScale(2, RoundingMode.HALF_UP)
                .movePointRight(2)
                .longValueExact();

        String receipt = "checkout_" + userId + "_"
                + System.currentTimeMillis();

        try {

            // Create Razorpay gateway order
            var razorpayOrder = paymentService.createRazorpayOrder(
                    amountInPaise,
                    "INR",
                    receipt
            );

            // Persist checkout session
            CheckoutSession session = new CheckoutSession();

            session.setUserId(userId);
            session.setRazorpayOrderId(
                    razorpayOrder.getString("id")
            );
            session.setTotalAmount(
                    totalAmount.setScale(2, RoundingMode.HALF_UP)
            );
            session.setCurrency("INR");
            session.setPaymentStatus(PaymentStatus.PENDING);

            // Persist checkout item snapshots
            for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {

                ProductResponse product = products.get(entry.getKey());

                CheckoutSessionItem item = new CheckoutSessionItem();

                item.setProductId(product.id());
                item.setProductName(product.name());
                item.setUnitPrice(product.price());
                item.setQuantity(entry.getValue());

                item.setSubtotal(
                        product.price().multiply(
                                BigDecimal.valueOf(entry.getValue())
                        )
                );

                session.addItem(item);
            }

            checkoutSessionRepository.save(session);

            return new CreatePaymentResponse(
                    razorpayConfig.getKeyId(),
                    razorpayOrder.getString("id"),
                    amountInPaise,
                    "INR"
            );

        } catch (RazorpayException exception) {

            throw new IllegalStateException(
                    "Unable to create Razorpay checkout order",
                    exception
            );
        }
    }
}
