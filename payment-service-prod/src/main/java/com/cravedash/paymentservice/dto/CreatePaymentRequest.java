package com.cravedash.paymentservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/**
 * The payable amount is always taken from the order. "amount" is optional; if you send it, it must
 * equal the order total (protects against paying a stale or wrong amount).
 */
public record CreatePaymentRequest(

        @NotNull
        Long orderId,

        @Positive
        BigDecimal amount

) {}
