package com.cravedash.orderservice.service;

import com.cravedash.orderservice.client.MenuItemResponse;
import com.cravedash.orderservice.client.RestaurantClient;
import com.cravedash.orderservice.client.RestaurantResponse;
import com.cravedash.orderservice.dto.CreateOrderRequest;
import com.cravedash.orderservice.dto.OrderItemRequest;
import com.cravedash.orderservice.dto.OrderResponse;
import com.cravedash.orderservice.entity.Order;
import com.cravedash.orderservice.entity.OrderItem;
import com.cravedash.orderservice.entity.OrderStatus;
import com.cravedash.orderservice.exception.ApiException;
import com.cravedash.orderservice.repository.OrderRepository;
import com.cravedash.orderservice.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * All methods return {@link OrderResponse}s that are mapped inside the transaction -
 * open-in-view is disabled, so returning entities with lazy collections would fail with
 * LazyInitializationException.
 */
@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final RestaurantClient restaurantClient;
    private final OrderMapper orderMapper;

    public OrderService(
            OrderRepository orderRepository,
            RestaurantClient restaurantClient,
            OrderMapper orderMapper) {

        this.orderRepository = orderRepository;
        this.restaurantClient = restaurantClient;
        this.orderMapper = orderMapper;
    }

    // Deliberately NOT @Transactional: it makes remote calls, and we don't want to hold a DB
    // connection while waiting for another service. orderRepository.save() runs in its own transaction.
    public OrderResponse createOrder(CreateOrderRequest request, CurrentUser user) {

        user.requireAuthenticated();

        Long customerId = resolveCustomerId(request, user);

        RestaurantResponse restaurant = restaurantClient.getRestaurant(request.restaurantId());

        if (!Boolean.TRUE.equals(restaurant.active())) {
            throw ApiException.conflict("Restaurant is not accepting orders: " + restaurant.name());
        }

        LocalDateTime now = LocalDateTime.now();

        Order order = Order.builder()
                .customerId(customerId)
                .restaurantId(request.restaurantId())
                .deliveryAddress(request.deliveryAddress().trim())
                .status(OrderStatus.CREATED)
                .totalAmount(BigDecimal.ZERO)
                .createdAt(now)
                .updatedAt(now)
                .build();

        BigDecimal total = BigDecimal.ZERO;

        for (OrderItemRequest itemRequest : request.items()) {

            MenuItemResponse menuItem = restaurantClient.getMenuItem(itemRequest.menuItemId());

            if (!request.restaurantId().equals(menuItem.restaurantId())) {
                throw ApiException.badRequest(
                        "Menu item " + menuItem.id() + " does not belong to restaurant " + request.restaurantId());
            }

            if (!Boolean.TRUE.equals(menuItem.available())) {
                throw ApiException.conflict("Menu item is unavailable: " + menuItem.name());
            }

            BigDecimal unitPrice = menuItem.price().setScale(2, RoundingMode.HALF_UP);
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(itemRequest.quantity()));

            order.getItems().add(OrderItem.builder()
                    .order(order)
                    .menuItemId(menuItem.id())
                    .itemName(menuItem.name())
                    .unitPrice(unitPrice)
                    .quantity(itemRequest.quantity())
                    .subtotal(subtotal)
                    .build());

            total = total.add(subtotal);
        }

        order.setTotalAmount(total);

        return orderMapper.toResponse(orderRepository.save(order));
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(Long id, CurrentUser user) {

        Order order = findOrThrow(id);
        assertCanAccess(order, user);

        return orderMapper.toResponse(order);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrders(CurrentUser user) {

        user.requireAuthenticated();
        if (!user.isAdmin()) {
            throw ApiException.forbidden("Only an ADMIN can list all orders");
        }

        return orderRepository.findAll().stream().map(orderMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersByCustomer(Long customerId, CurrentUser user) {

        user.requireAuthenticated();
        if (!user.isAdmin() && !(user.isCustomer() && customerId.equals(user.id()))) {
            throw ApiException.forbidden("You can only view your own orders");
        }

        return orderRepository.findByCustomerId(customerId).stream().map(orderMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersByRestaurant(Long restaurantId, CurrentUser user) {

        user.requireAuthenticated();
        if (!user.isAdmin() && !user.ownsRestaurant(restaurantId)) {
            throw ApiException.forbidden("You can only view orders of your own restaurant");
        }

        return orderRepository.findByRestaurantId(restaurantId).stream().map(orderMapper::toResponse).toList();
    }

    /** ADMIN or the RESTAURANT_OWNER of the order's restaurant. Customers cancel via DELETE. */
    @Transactional
    public OrderResponse updateStatus(Long id, OrderStatus status, CurrentUser user) {

        user.requireAuthenticated();

        Order order = findOrThrow(id);

        if (!user.isAdmin() && !user.ownsRestaurant(order.getRestaurantId())) {
            throw ApiException.forbidden("Only an ADMIN or the owner of this restaurant can update order status");
        }

        transition(order, status);

        return orderMapper.toResponse(orderRepository.save(order));
    }

    /** DELETE /orders/{id} cancels the order (soft delete); the record is kept with status CANCELLED. */
    @Transactional
    public void cancelOrder(Long id, CurrentUser user) {

        Order order = findOrThrow(id);
        assertCanAccess(order, user);

        transition(order, OrderStatus.CANCELLED);

        orderRepository.save(order);
    }

    // ---------------------------------------------------------------- helpers

    private Long resolveCustomerId(CreateOrderRequest request, CurrentUser user) {

        if (user.isCustomer()) {
            if (request.customerId() != null && !request.customerId().equals(user.id())) {
                throw ApiException.forbidden("You can only place orders for yourself");
            }
            return user.id();
        }

        if (user.isAdmin()) {
            if (request.customerId() == null) {
                throw ApiException.badRequest("customerId is required when an ADMIN places an order");
            }
            return request.customerId();
        }

        throw ApiException.forbidden("Only customers can place orders");
    }

    private void transition(Order order, OrderStatus next) {

        if (!order.getStatus().canTransitionTo(next)) {
            throw ApiException.conflict(
                    "Cannot change order status from " + order.getStatus() + " to " + next);
        }

        order.setStatus(next);
        order.setUpdatedAt(LocalDateTime.now());
    }

    private void assertCanAccess(Order order, CurrentUser user) {

        user.requireAuthenticated();

        boolean allowed = user.isAdmin()
                || (user.isCustomer() && order.getCustomerId().equals(user.id()))
                || user.ownsRestaurant(order.getRestaurantId());

        if (!allowed) {
            throw ApiException.forbidden("You do not have access to this order");
        }
    }

    private Order findOrThrow(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Order not found with id: " + id));
    }
}
