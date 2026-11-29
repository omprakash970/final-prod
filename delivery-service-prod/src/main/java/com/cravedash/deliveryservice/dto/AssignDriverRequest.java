package com.cravedash.deliveryservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AssignDriverRequest(

        @NotBlank(message = "Driver name is required")
        @Size(max = 120, message = "Driver name must be at most 120 characters")
        String driverName,

        @NotBlank(message = "Driver phone is required")
        @Size(max = 30, message = "Driver phone must be at most 30 characters")
        String driverPhone
) {}
