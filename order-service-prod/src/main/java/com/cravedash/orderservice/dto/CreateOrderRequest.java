package com.cravedash.orderservice.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * customerId is optional for CUSTOMER callers (the authenticated user is always used; if supplied it
 * must match) and required when an ADMIN places an order on behalf of a customer.
 * deliveryAddress is required so the restaurant and delivery-service know where to deliver the order.
 */
public record CreateOrderRequest(

        Long customerId,

        @NotNull
        Long restaurantId,

        @NotBlank(message = "Delivery address is required")
        @Size(max = 500, message = "Delivery address must be at most 500 characters")
        String deliveryAddress,

        @NotEmpty
        @Valid
        List<OrderItemRequest> items

) {}
