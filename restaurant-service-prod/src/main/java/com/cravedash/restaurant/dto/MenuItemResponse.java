package com.cravedash.restaurant.dto;

import com.cravedash.restaurant.entity.MenuItem;

import java.math.BigDecimal;

public record MenuItemResponse(
        Long id,
        Long restaurantId,
        String name,
        String description,
        BigDecimal price,
        Boolean available
) {

    public static MenuItemResponse from(MenuItem m) {
        return new MenuItemResponse(
                m.getId(),
                m.getRestaurant().getId(),
                m.getName(),
                m.getDescription(),
                m.getPrice(),
                m.getAvailable()
        );
    }
}
