
package com.ecommerce.order.exception;

public class PaymentRecoveryException extends RuntimeException {

    public PaymentRecoveryException(String message) {
        super(message);
    }

    public PaymentRecoveryException(String message, Throwable cause) {
        super(message, cause);
    }
}
