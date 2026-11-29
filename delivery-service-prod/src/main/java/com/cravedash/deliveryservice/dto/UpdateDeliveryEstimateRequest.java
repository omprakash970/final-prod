package com.cravedash.deliveryservice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateDeliveryEstimateRequest(

        @NotNull(message = "Estimated delivery minutes is required")
        @Min(value = 5, message = "Estimated delivery time must be at least 5 minutes")
        @Max(value = 240, message = "Estimated delivery time must not exceed 240 minutes")
        Integer estimatedDeliveryMinutes,

        @Size(max = 500, message = "Owner notes must be at most 500 characters")
        String ownerNotes
) {}
