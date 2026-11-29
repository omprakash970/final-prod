package com.cravedash.paymentservice.entity;

public enum PaymentStatus {

    PENDING,
    SUCCESS,
    FAILED,
    REFUNDED;

    /** PENDING -> SUCCESS | FAILED, SUCCESS -> REFUNDED. FAILED and REFUNDED are final. */
    public boolean canTransitionTo(PaymentStatus next) {
        return switch (this) {
            case PENDING -> next == SUCCESS || next == FAILED;
            case SUCCESS -> next == REFUNDED;
            case FAILED, REFUNDED -> false;
        };
    }
}
