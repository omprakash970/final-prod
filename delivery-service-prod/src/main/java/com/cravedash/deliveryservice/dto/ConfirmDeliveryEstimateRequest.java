package com.cravedash.deliveryservice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Submitted by the RESTAURANT_OWNER (or ADMIN) after reviewing the incoming order
 * (its items and customer deliveryAddress). Sets the delivery estimation time in minutes
 * and confirms the order back to the customer.
 */
public record ConfirmDeliveryEstimateRequest(

        @NotNull(message = "Order ID is required")
        Long orderId,

        @NotNull(message = "Estimated delivery minutes is required")
        @Min(value = 5, message = "Estimated delivery time must be at least 5 minutes")
        @Max(value = 240, message = "Estimated delivery time must not exceed 240 minutes")
        Integer estimatedDeliveryMinutes,

        @Size(max = 500, message = "Owner notes must be at most 500 characters")
        String ownerNotes
) {}
