package com.cravedash.deliveryservice.service;

import com.cravedash.deliveryservice.client.OrderClient;
import com.cravedash.deliveryservice.client.OrderResponse;
import com.cravedash.deliveryservice.client.RestaurantClient;
import com.cravedash.deliveryservice.client.RestaurantResponse;
import com.cravedash.deliveryservice.dto.AssignDriverRequest;
import com.cravedash.deliveryservice.dto.ConfirmDeliveryEstimateRequest;
import com.cravedash.deliveryservice.dto.DeliveryResponse;
import com.cravedash.deliveryservice.dto.UpdateDeliveryEstimateRequest;
import com.cravedash.deliveryservice.entity.Delivery;
import com.cravedash.deliveryservice.entity.DeliveryStatus;
import com.cravedash.deliveryservice.exception.ApiException;
import com.cravedash.deliveryservice.repository.DeliveryRepository;
import com.cravedash.deliveryservice.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class DeliveryService {

    private final DeliveryRepository deliveryRepository;
    private final OrderClient orderClient;
    private final RestaurantClient restaurantClient;

    public DeliveryService(
            DeliveryRepository deliveryRepository,
            OrderClient orderClient,
            RestaurantClient restaurantClient) {
        this.deliveryRepository = deliveryRepository;
        this.orderClient = orderClient;
        this.restaurantClient = restaurantClient;
    }

    /**
     * Step 1 for Restaurant Owner: Inspect incoming orders (including items and customer deliveryAddress)
     * for their restaurant before providing a delivery time estimate and confirming.
     */
    public List<OrderResponse> getPendingOrdersForRestaurant(Long restaurantId, CurrentUser user) {
        user.requireAuthenticated();
        if (!user.isAdmin() && !user.ownsRestaurant(restaurantId)) {
            throw ApiException.forbidden("Only the owner of restaurant " + restaurantId + " or an ADMIN can view incoming orders");
        }

        return orderClient.getRestaurantOrders(restaurantId, user).stream()
                .filter(o -> "CREATED".equals(o.status()))
                .toList();
    }

    /**
     * Step 2 for Restaurant Owner: After seeing the order items & customer deliveryAddress,
     * submit the delivery estimation time (in minutes), create the delivery record, and confirm
     * the order back (transitioning Order status from CREATED -> CONFIRMED).
     */
    public DeliveryResponse confirmOrderWithDeliveryEstimate(
            ConfirmDeliveryEstimateRequest request,
            CurrentUser user) {

        user.requireAuthenticated();
        if (!user.isAdmin() && !user.isOwner()) {
            throw ApiException.forbidden("Only a RESTAURANT_OWNER or ADMIN can provide delivery estimates and confirm orders");
        }

        OrderResponse order = orderClient.getOrder(request.orderId(), user);

        if (!user.isAdmin() && !user.ownsRestaurant(order.restaurantId())) {
            throw ApiException.forbidden("You can only confirm delivery estimates for your own restaurant's orders");
        }

        if (!"CREATED".equals(order.status())) {
            throw ApiException.conflict(
                    "Order " + order.id() + " cannot be confirmed because its current status is " + order.status());
        }

        if (order.deliveryAddress() == null || order.deliveryAddress().isBlank()) {
            throw ApiException.badRequest("Order " + order.id() + " is missing a customer delivery address");
        }

        if (deliveryRepository.existsByOrderId(order.id())) {
            throw ApiException.conflict("Delivery estimation has already been confirmed for order " + order.id());
        }

        RestaurantResponse restaurant = restaurantClient.getRestaurant(order.restaurantId());

        // Confirm the order back in order-service (CREATED -> CONFIRMED)
        OrderResponse confirmedOrder = orderClient.updateOrderStatus(order.id(), "CONFIRMED", user);

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime etaTimestamp = now.plusMinutes(request.estimatedDeliveryMinutes());

        Delivery delivery = Delivery.builder()
                .orderId(order.id())
                .customerId(order.customerId())
                .restaurantId(order.restaurantId())
                .pickupAddress(restaurant.address())
                .deliveryAddress(order.deliveryAddress())
                .estimatedDeliveryMinutes(request.estimatedDeliveryMinutes())
                .estimatedDeliveryTime(etaTimestamp)
                .ownerNotes(request.ownerNotes())
                .status(DeliveryStatus.CONFIRMED_WITH_ETA)
                .confirmedAt(now)
                .createdAt(now)
                .updatedAt(now)
                .build();

        Delivery saved = deliveryRepository.save(delivery);
        return DeliveryResponse.from(saved, confirmedOrder.status());
    }

    @Transactional(readOnly = true)
    public DeliveryResponse getDeliveryById(Long id, CurrentUser user) {
        user.requireAuthenticated();
        Delivery delivery = findOrThrow(id);
        assertCanAccess(delivery, user);
        return DeliveryResponse.from(delivery, null);
    }

    @Transactional(readOnly = true)
    public DeliveryResponse getDeliveryByOrderId(Long orderId, CurrentUser user) {
        user.requireAuthenticated();
        Delivery delivery = deliveryRepository.findByOrderId(orderId)
                .orElseThrow(() -> ApiException.notFound("Delivery not found for order id: " + orderId));
        assertCanAccess(delivery, user);
        return DeliveryResponse.from(delivery, null);
    }

    @Transactional(readOnly = true)
    public List<DeliveryResponse> getAllDeliveries(CurrentUser user) {
        user.requireAuthenticated();
        if (!user.isAdmin()) {
            throw ApiException.forbidden("Only an ADMIN can list all deliveries");
        }
        return deliveryRepository.findAll().stream()
                .map(d -> DeliveryResponse.from(d, null))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DeliveryResponse> getDeliveriesByCustomer(Long customerId, CurrentUser user) {
        user.requireAuthenticated();
        if (!user.isAdmin() && !(user.isCustomer() && customerId.equals(user.id()))) {
            throw ApiException.forbidden("You can only view your own deliveries");
        }
        return deliveryRepository.findByCustomerId(customerId).stream()
                .map(d -> DeliveryResponse.from(d, null))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DeliveryResponse> getDeliveriesByRestaurant(Long restaurantId, CurrentUser user) {
        user.requireAuthenticated();
        if (!user.isAdmin() && !user.ownsRestaurant(restaurantId)) {
            throw ApiException.forbidden("You can only view deliveries for your own restaurant");
        }
        return deliveryRepository.findByRestaurantId(restaurantId).stream()
                .map(d -> DeliveryResponse.from(d, null))
                .toList();
    }

    @Transactional
    public DeliveryResponse updateEstimate(Long id, UpdateDeliveryEstimateRequest request, CurrentUser user) {
        user.requireAuthenticated();
        Delivery delivery = findOrThrow(id);

        if (!user.isAdmin() && !user.ownsRestaurant(delivery.getRestaurantId())) {
            throw ApiException.forbidden("Only the restaurant owner or an ADMIN can update delivery estimates");
        }

        if (delivery.getStatus() == DeliveryStatus.DELIVERED || delivery.getStatus() == DeliveryStatus.CANCELLED) {
            throw ApiException.conflict("Cannot update estimate for a " + delivery.getStatus() + " delivery");
        }

        LocalDateTime now = LocalDateTime.now();
        delivery.setEstimatedDeliveryMinutes(request.estimatedDeliveryMinutes());
        delivery.setEstimatedDeliveryTime(now.plusMinutes(request.estimatedDeliveryMinutes()));
        if (request.ownerNotes() != null) {
            delivery.setOwnerNotes(request.ownerNotes());
        }
        delivery.setUpdatedAt(now);

        return DeliveryResponse.from(deliveryRepository.save(delivery), null);
    }

    @Transactional
    public DeliveryResponse assignDriver(Long id, AssignDriverRequest request, CurrentUser user) {
        user.requireAuthenticated();
        Delivery delivery = findOrThrow(id);

        if (!user.isAdmin() && !user.ownsRestaurant(delivery.getRestaurantId())) {
            throw ApiException.forbidden("Only the restaurant owner or an ADMIN can assign a driver");
        }

        if (!delivery.getStatus().canTransitionTo(DeliveryStatus.DRIVER_ASSIGNED)) {
            throw ApiException.conflict("Cannot assign driver when delivery status is " + delivery.getStatus());
        }

        delivery.setDriverName(request.driverName().trim());
        delivery.setDriverPhone(request.driverPhone().trim());
        delivery.setStatus(DeliveryStatus.DRIVER_ASSIGNED);
        delivery.setUpdatedAt(LocalDateTime.now());

        return DeliveryResponse.from(deliveryRepository.save(delivery), null);
    }

    public DeliveryResponse updateDeliveryStatus(Long id, DeliveryStatus nextStatus, CurrentUser user) {
        user.requireAuthenticated();
        Delivery delivery = findOrThrow(id);

        if (!user.isAdmin() && !user.ownsRestaurant(delivery.getRestaurantId())) {
            throw ApiException.forbidden("Only the restaurant owner or an ADMIN can update delivery status");
        }

        if (!delivery.getStatus().canTransitionTo(nextStatus)) {
            throw ApiException.conflict(
                    "Cannot change delivery status from " + delivery.getStatus() + " to " + nextStatus);
        }

        // Sync order lifecycle when delivery hits key milestones
        String syncedOrderStatus = null;
        if (nextStatus == DeliveryStatus.PICKED_UP || nextStatus == DeliveryStatus.IN_TRANSIT) {
            OrderResponse ord = orderClient.getOrder(delivery.getOrderId(), user);
            if ("CONFIRMED".equals(ord.status())) {
                ord = orderClient.updateOrderStatus(delivery.getOrderId(), "PREPARING", user);
            }
            if ("PREPARING".equals(ord.status())) {
                ord = orderClient.updateOrderStatus(delivery.getOrderId(), "OUT_FOR_DELIVERY", user);
            }
            syncedOrderStatus = ord.status();
        } else if (nextStatus == DeliveryStatus.DELIVERED) {
            OrderResponse ord = orderClient.updateOrderStatus(delivery.getOrderId(), "DELIVERED", user);
            syncedOrderStatus = ord.status();
        } else if (nextStatus == DeliveryStatus.CANCELLED) {
            OrderResponse ord = orderClient.updateOrderStatus(delivery.getOrderId(), "CANCELLED", user);
            syncedOrderStatus = ord.status();
        }

        delivery.setStatus(nextStatus);
        delivery.setUpdatedAt(LocalDateTime.now());

        return DeliveryResponse.from(deliveryRepository.save(delivery), syncedOrderStatus);
    }

    // ---------------------------------------------------------------- helpers

    private void assertCanAccess(Delivery delivery, CurrentUser user) {
        boolean allowed = user.isAdmin()
                || (user.isCustomer() && delivery.getCustomerId().equals(user.id()))
                || user.ownsRestaurant(delivery.getRestaurantId());

        if (!allowed) {
            throw ApiException.forbidden("You do not have access to this delivery");
        }
    }

    private Delivery findOrThrow(Long id) {
        return deliveryRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Delivery not found with id: " + id));
    }
}
