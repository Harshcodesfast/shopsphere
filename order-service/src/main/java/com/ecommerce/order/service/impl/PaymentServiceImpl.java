package com.ecommerce.order.service.impl;

import org.json.JSONObject;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.ecommerce.order.config.RazorpayConfig;
import com.ecommerce.order.service.PaymentService;
import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

	private final RazorpayClient razorpayClient;
	private final RazorpayConfig razorpayConfig;
	private static final RestClient restClient = RestClient.create();

	@Override
	public JSONObject createRazorpayOrder(Long amount, String currency, String receipt) throws RazorpayException {

		JSONObject orderRequest = new JSONObject();

		orderRequest.put("amount", amount);
		orderRequest.put("currency", currency);
		orderRequest.put("receipt", receipt);

		Order razorpayOrder = razorpayClient.orders.create(orderRequest);

		return razorpayOrder.toJson();
	}

	@Override
	public boolean verifyPaymentSignature(String razorpayOrderId, String razorpayPaymentId, String razorpaySignature) {

		try {
			JSONObject attributes = new JSONObject();

			attributes.put("razorpay_order_id", razorpayOrderId);
			attributes.put("razorpay_payment_id", razorpayPaymentId);
			attributes.put("razorpay_signature", razorpaySignature);

			return Utils.verifyPaymentSignature(attributes, razorpayConfig.getKeySecret());

		} catch (RazorpayException exception) {
			throw new IllegalStateException("Payment signature verification failed", exception);
		}
	}

	@Override
	public JSONObject fetchPayment(String razorpayPaymentId) throws RazorpayException {

		var payment = razorpayClient.payments.fetch(razorpayPaymentId);

		return payment.toJson();
	}

	@Override
	public JSONObject refundPayment(
	        String razorpayPaymentId,
	        String receipt
	) throws RazorpayException {

	    if (receipt == null || receipt.isBlank()) {
	        throw new IllegalArgumentException(
	                "Refund idempotency key cannot be empty"
	        );
	    }

	    JSONObject refundRequest = new JSONObject();
	    refundRequest.put("receipt", receipt);

	    try {
	        String response = restClient.post()
	                .uri(
	                    "https://api.razorpay.com/v1/payments/{id}/refund",
	                    razorpayPaymentId
	                )
	                .headers(headers -> {
	                    headers.setBasicAuth(
	                            razorpayConfig.getKeyId(),
	                            razorpayConfig.getKeySecret()
	                    );
	                    headers.set(
	                            "X-Refund-Idempotency",
	                            receipt
	                    );
	                    headers.setContentType(MediaType.APPLICATION_JSON);
	                })
	                .body(refundRequest.toString())
	                .retrieve()
	                .body(String.class);

	        return new JSONObject(response);

	    } catch (RestClientException exception) {
	        throw new RazorpayException(
	                "Razorpay refund request failed: "
	                        + exception.getMessage()
	        );
	    }
	}
	@Override
	public JSONObject fetchRefund(String refundId) throws RazorpayException {

	    var refund = razorpayClient.refunds.fetch(refundId);

	    return refund.toJson();
	}
}