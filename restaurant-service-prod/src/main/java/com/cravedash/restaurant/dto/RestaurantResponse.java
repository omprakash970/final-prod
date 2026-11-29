package com.cravedash.restaurant.dto;

import com.cravedash.restaurant.entity.Restaurant;

public record RestaurantResponse(
        Long id,
        String name,
        String address,
        String phone,
        Boolean active
) {

    public static RestaurantResponse from(Restaurant r) {
        return new RestaurantResponse(r.getId(), r.getName(), r.getAddress(), r.getPhone(), r.getActive());
    }
}
