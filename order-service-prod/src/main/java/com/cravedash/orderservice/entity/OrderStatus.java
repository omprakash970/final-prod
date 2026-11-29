package com.cravedash.orderservice.entity;

public enum OrderStatus {

    CREATED,
    CONFIRMED,
    PREPARING,
    OUT_FOR_DELIVERY,
    DELIVERED,
    CANCELLED;

    /**
     * Allowed life-cycle:
     * CREATED -> CONFIRMED -> PREPARING -> OUT_FOR_DELIVERY -> DELIVERED,
     * and CANCELLED from CREATED / CONFIRMED / PREPARING. DELIVERED and CANCELLED are final.
     */
    public boolean canTransitionTo(OrderStatus next) {
        return switch (this) {
            case CREATED -> next == CONFIRMED || next == CANCELLED;
            case CONFIRMED -> next == PREPARING || next == CANCELLED;
            case PREPARING -> next == OUT_FOR_DELIVERY || next == CANCELLED;
            case OUT_FOR_DELIVERY -> next == DELIVERED;
            case DELIVERED, CANCELLED -> false;
        };
    }
}
