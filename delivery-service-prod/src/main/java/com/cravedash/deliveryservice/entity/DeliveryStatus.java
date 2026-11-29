package com.cravedash.deliveryservice.entity;

public enum DeliveryStatus {

    PENDING_ESTIMATION,
    CONFIRMED_WITH_ETA,
    DRIVER_ASSIGNED,
    PICKED_UP,
    IN_TRANSIT,
    DELIVERED,
    CANCELLED;

    /**
     * Allowed life-cycle:
     * PENDING_ESTIMATION -> CONFIRMED_WITH_ETA -> DRIVER_ASSIGNED -> PICKED_UP -> IN_TRANSIT -> DELIVERED
     * CANCELLED allowed prior to DELIVERED.
     */
    public boolean canTransitionTo(DeliveryStatus next) {
        return switch (this) {
            case PENDING_ESTIMATION -> next == CONFIRMED_WITH_ETA || next == CANCELLED;
            case CONFIRMED_WITH_ETA -> next == DRIVER_ASSIGNED || next == PICKED_UP || next == CANCELLED;
            case DRIVER_ASSIGNED -> next == PICKED_UP || next == CANCELLED;
            case PICKED_UP -> next == IN_TRANSIT || next == CANCELLED;
            case IN_TRANSIT -> next == DELIVERED || next == CANCELLED;
            case DELIVERED, CANCELLED -> false;
        };
    }
}
