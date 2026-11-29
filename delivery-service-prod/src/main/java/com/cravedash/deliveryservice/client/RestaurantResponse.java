package com.cravedash.deliveryservice.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RestaurantResponse(
        Long id,
        String name,
        String address,
        String phone,
        Boolean active
) {}
