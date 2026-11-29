package com.cravedash.deliveryservice.dto;

import com.cravedash.deliveryservice.entity.Delivery;
import com.cravedash.deliveryservice.entity.DeliveryStatus;

import java.time.LocalDateTime;

public record DeliveryResponse(
        Long id,
        Long orderId,
        Long customerId,
        Long restaurantId,
        String pickupAddress,
        String deliveryAddress,
        Integer estimatedDeliveryMinutes,
        LocalDateTime estimatedDeliveryTime,
        String ownerNotes,
        String driverName,
        String driverPhone,
        DeliveryStatus status,
        String orderStatus,
        LocalDateTime confirmedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static DeliveryResponse from(Delivery d, String orderStatus) {
        return new DeliveryResponse(
                d.getId(),
                d.getOrderId(),
                d.getCustomerId(),
                d.getRestaurantId(),
                d.getPickupAddress(),
                d.getDeliveryAddress(),
                d.getEstimatedDeliveryMinutes(),
                d.getEstimatedDeliveryTime(),
                d.getOwnerNotes(),
                d.getDriverName(),
                d.getDriverPhone(),
                d.getStatus(),
                orderStatus,
                d.getConfirmedAt(),
                d.getCreatedAt(),
                d.getUpdatedAt()
        );
    }
}
