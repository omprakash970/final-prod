package com.cravedash.deliveryservice.controller;

import com.cravedash.deliveryservice.client.OrderResponse;
import com.cravedash.deliveryservice.dto.AssignDriverRequest;
import com.cravedash.deliveryservice.dto.ConfirmDeliveryEstimateRequest;
import com.cravedash.deliveryservice.dto.DeliveryResponse;
import com.cravedash.deliveryservice.dto.UpdateDeliveryEstimateRequest;
import com.cravedash.deliveryservice.entity.DeliveryStatus;
import com.cravedash.deliveryservice.security.CurrentUser;
import com.cravedash.deliveryservice.service.DeliveryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/deliveries")
public class DeliveryController {

    private final DeliveryService deliveryService;

    public DeliveryController(DeliveryService deliveryService) {
        this.deliveryService = deliveryService;
    }

    /**
     * Allows a restaurant owner to inspect incoming CREATED orders (items + customer deliveryAddress)
     * awaiting delivery time estimation and confirmation.
     */
    @GetMapping("/restaurant/{restaurantId}/pending-orders")
    public ResponseEntity<List<OrderResponse>> getPendingOrdersForRestaurant(
            @PathVariable Long restaurantId,
            CurrentUser user) {

        return ResponseEntity.ok(deliveryService.getPendingOrdersForRestaurant(restaurantId, user));
    }

    /**
     * Restaurant owner submits estimated delivery time (minutes) after reviewing the order,
     * creating the delivery record and confirming the order back (CREATED -> CONFIRMED).
     */
    @PostMapping("/confirm")
    public ResponseEntity<DeliveryResponse> confirmOrderWithEstimate(
            @Valid @RequestBody ConfirmDeliveryEstimateRequest request,
            CurrentUser user) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(deliveryService.confirmOrderWithDeliveryEstimate(request, user));
    }

    @GetMapping
    public ResponseEntity<List<DeliveryResponse>> getAllDeliveries(CurrentUser user) {
        return ResponseEntity.ok(deliveryService.getAllDeliveries(user));
    }

    @GetMapping("/{id}")
    public ResponseEntity<DeliveryResponse> getDeliveryById(
            @PathVariable Long id,
            CurrentUser user) {

        return ResponseEntity.ok(deliveryService.getDeliveryById(id, user));
    }

    @GetMapping("/order/{orderId}")
    public ResponseEntity<DeliveryResponse> getDeliveryByOrderId(
            @PathVariable Long orderId,
            CurrentUser user) {

        return ResponseEntity.ok(deliveryService.getDeliveryByOrderId(orderId, user));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<DeliveryResponse>> getCustomerDeliveries(
            @PathVariable Long customerId,
            CurrentUser user) {

        return ResponseEntity.ok(deliveryService.getDeliveriesByCustomer(customerId, user));
    }

    @GetMapping("/restaurant/{restaurantId}")
    public ResponseEntity<List<DeliveryResponse>> getRestaurantDeliveries(
            @PathVariable Long restaurantId,
            CurrentUser user) {

        return ResponseEntity.ok(deliveryService.getDeliveriesByRestaurant(restaurantId, user));
    }

    @PatchMapping("/{id}/estimate")
    public ResponseEntity<DeliveryResponse> updateEstimate(
            @PathVariable Long id,
            @Valid @RequestBody UpdateDeliveryEstimateRequest request,
            CurrentUser user) {

        return ResponseEntity.ok(deliveryService.updateEstimate(id, request, user));
    }

    @PatchMapping("/{id}/driver")
    public ResponseEntity<DeliveryResponse> assignDriver(
            @PathVariable Long id,
            @Valid @RequestBody AssignDriverRequest request,
            CurrentUser user) {

        return ResponseEntity.ok(deliveryService.assignDriver(id, request, user));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<DeliveryResponse> updateStatus(
            @PathVariable Long id,
            @RequestParam DeliveryStatus status,
            CurrentUser user) {

        return ResponseEntity.ok(deliveryService.updateDeliveryStatus(id, status, user));
    }
}
