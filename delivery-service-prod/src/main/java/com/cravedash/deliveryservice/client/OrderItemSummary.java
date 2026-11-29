package com.cravedash.deliveryservice.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderItemSummary(
        Long id,
        Long menuItemId,
        String itemName,
        BigDecimal unitPrice,
        Integer quantity,
        BigDecimal subtotal
) {}
