package com.cravedash.deliveryservice.security;

import com.cravedash.deliveryservice.exception.ApiException;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Caller identity as established by the API Gateway.
 * <p>
 * The gateway validates the JWT and forwards the identity in the X-User-* headers
 * (it strips any client-supplied copies). Downstream services therefore must only be
 * reachable through the gateway.
 */
public record CurrentUser(Long id, String username, String role, Long restaurantId) {

    public static final String HEADER_ID = "X-User-Id";
    public static final String HEADER_NAME = "X-User-Name";
    public static final String HEADER_ROLE = "X-User-Role";
    public static final String HEADER_RESTAURANT_ID = "X-Restaurant-Id";

    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_CUSTOMER = "CUSTOMER";
    public static final String ROLE_OWNER = "RESTAURANT_OWNER";

    public static CurrentUser fromHeaders(Function<String, String> header) {
        return new CurrentUser(
                parseLong(header.apply(HEADER_ID)),
                header.apply(HEADER_NAME),
                header.apply(HEADER_ROLE),
                parseLong(header.apply(HEADER_RESTAURANT_ID))
        );
    }

    private static Long parseLong(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public boolean isAnonymous() {
        return id == null || role == null;
    }

    public boolean isAdmin() {
        return ROLE_ADMIN.equals(role);
    }

    public boolean isCustomer() {
        return ROLE_CUSTOMER.equals(role);
    }

    public boolean isOwner() {
        return ROLE_OWNER.equals(role);
    }

    public boolean ownsRestaurant(Long restaurantId) {
        return isOwner() && this.restaurantId != null && this.restaurantId.equals(restaurantId);
    }

    public CurrentUser requireAuthenticated() {
        if (isAnonymous()) {
            throw ApiException.unauthorized("Authentication required");
        }
        return this;
    }

    /** Headers to forward on service-to-service calls so the callee can authorize the same caller. */
    public Map<String, String> toHeaders() {
        Map<String, String> headers = new LinkedHashMap<>();
        if (id != null) headers.put(HEADER_ID, String.valueOf(id));
        if (username != null) headers.put(HEADER_NAME, username);
        if (role != null) headers.put(HEADER_ROLE, role);
        if (restaurantId != null) headers.put(HEADER_RESTAURANT_ID, String.valueOf(restaurantId));
        return headers;
    }
}
