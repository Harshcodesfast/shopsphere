package com.ecommerce.order.service;

import com.razorpay.RazorpayException;
import org.json.JSONObject;

public interface PaymentService {

    JSONObject createRazorpayOrder(
            Long amount,
            String currency,
            String receipt
    ) throws RazorpayException;
    
    boolean verifyPaymentSignature(
            String razorpayOrderId,
            String razorpayPaymentId,
            String razorpaySignature
    );
    JSONObject fetchPayment(String razorpayPaymentId)
            throws RazorpayException;
    
    JSONObject refundPayment(
            String razorpayPaymentId,
            String receipt
    ) throws RazorpayException;
    
    JSONObject fetchRefund(String refundId) throws RazorpayException;
}