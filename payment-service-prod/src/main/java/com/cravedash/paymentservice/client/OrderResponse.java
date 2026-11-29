package com.cravedash.paymentservice.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderResponse(
        Long id,
        Long customerId,
        Long restaurantId,
        String status,
        BigDecimal totalAmount
) {}
