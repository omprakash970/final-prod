package com.cravedash.orderservice.controller;

import com.cravedash.orderservice.dto.CreateOrderRequest;
import com.cravedash.orderservice.dto.OrderResponse;
import com.cravedash.orderservice.entity.OrderStatus;
import com.cravedash.orderservice.security.CurrentUser;
import com.cravedash.orderservice.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @Valid @RequestBody CreateOrderRequest request,
            CurrentUser user) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(orderService.createOrder(request, user));
    }

    @GetMapping
    public ResponseEntity<List<OrderResponse>> getAllOrders(CurrentUser user) {
        return ResponseEntity.ok(orderService.getAllOrders(user));
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderResponse> getOrder(
            @PathVariable Long id,
            CurrentUser user) {

        return ResponseEntity.ok(orderService.getOrder(id, user));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<OrderResponse>> getCustomerOrders(
            @PathVariable Long customerId,
            CurrentUser user) {

        return ResponseEntity.ok(orderService.getOrdersByCustomer(customerId, user));
    }

    @GetMapping("/restaurant/{restaurantId}")
    public ResponseEntity<List<OrderResponse>> getRestaurantOrders(
            @PathVariable Long restaurantId,
            CurrentUser user) {

        return ResponseEntity.ok(orderService.getOrdersByRestaurant(restaurantId, user));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<OrderResponse> updateStatus(
            @PathVariable Long id,
            @RequestParam OrderStatus status,
            CurrentUser user) {

        return ResponseEntity.ok(orderService.updateStatus(id, status, user));
    }

    /** Cancels the order (status becomes CANCELLED). */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancelOrder(
            @PathVariable Long id,
            CurrentUser user) {

        orderService.cancelOrder(id, user);

        return ResponseEntity.noContent().build();
    }
}
