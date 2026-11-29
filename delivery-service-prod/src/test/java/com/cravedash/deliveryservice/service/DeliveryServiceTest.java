package com.cravedash.deliveryservice.service;

import com.cravedash.deliveryservice.client.*;
import com.cravedash.deliveryservice.dto.AssignDriverRequest;
import com.cravedash.deliveryservice.dto.ConfirmDeliveryEstimateRequest;
import com.cravedash.deliveryservice.dto.DeliveryResponse;
import com.cravedash.deliveryservice.entity.Delivery;
import com.cravedash.deliveryservice.entity.DeliveryStatus;
import com.cravedash.deliveryservice.exception.ApiException;
import com.cravedash.deliveryservice.repository.DeliveryRepository;
import com.cravedash.deliveryservice.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeliveryServiceTest {

    @Mock private DeliveryRepository deliveryRepository;
    @Mock private OrderClient orderClient;
    @Mock private RestaurantClient restaurantClient;

    private DeliveryService deliveryService;

    private final CurrentUser owner = new CurrentUser(5L, "owner1", "RESTAURANT_OWNER", 20L);
    private final CurrentUser customer = new CurrentUser(10L, "cust1", "CUSTOMER", null);

    @BeforeEach
    void setUp() {
        deliveryService = new DeliveryService(deliveryRepository, orderClient, restaurantClient);
    }

    @Test
    void confirmOrderWithDeliveryEstimateCreatesDeliveryAndConfirmsOrder() {
        OrderResponse incomingOrder = new OrderResponse(
                100L, 10L, 20L, "742 Evergreen Terrace", "CREATED",
                new BigDecimal("35.00"), LocalDateTime.now(), LocalDateTime.now(),
                List.of(new OrderItemSummary(1L, 30L, "Burger", new BigDecimal("17.50"), 2, new BigDecimal("35.00")))
        );
        OrderResponse confirmedOrder = new OrderResponse(
                100L, 10L, 20L, "742 Evergreen Terrace", "CONFIRMED",
                new BigDecimal("35.00"), incomingOrder.createdAt(), LocalDateTime.now(),
                incomingOrder.items()
        );
        RestaurantResponse restaurant = new RestaurantResponse(20L, "Burger Barn", "100 Main St", "555-0100", true);

        when(orderClient.getOrder(100L, owner)).thenReturn(incomingOrder);
        when(deliveryRepository.existsByOrderId(100L)).thenReturn(false);
        when(restaurantClient.getRestaurant(20L)).thenReturn(restaurant);
        when(orderClient.updateOrderStatus(100L, "CONFIRMED", owner)).thenReturn(confirmedOrder);
        when(deliveryRepository.save(any(Delivery.class))).thenAnswer(inv -> {
            Delivery d = inv.getArgument(0);
            d.setId(500L);
            return d;
        });

        DeliveryResponse response = deliveryService.confirmOrderWithDeliveryEstimate(
                new ConfirmDeliveryEstimateRequest(100L, 35, "Freshly prepared, rider dispatched soon"), owner);

        assertEquals(500L, response.id());
        assertEquals(100L, response.orderId());
        assertEquals("100 Main St", response.pickupAddress());
        assertEquals("742 Evergreen Terrace", response.deliveryAddress());
        assertEquals(35, response.estimatedDeliveryMinutes());
        assertEquals(DeliveryStatus.CONFIRMED_WITH_ETA, response.status());
        assertEquals("CONFIRMED", response.orderStatus());
        verify(orderClient).updateOrderStatus(100L, "CONFIRMED", owner);
    }

    @Test
    void customerCannotConfirmDeliveryEstimate() {
        ApiException ex = assertThrows(ApiException.class,
                () -> deliveryService.confirmOrderWithDeliveryEstimate(
                        new ConfirmDeliveryEstimateRequest(100L, 30, null), customer));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verifyNoInteractions(orderClient);
    }

    @Test
    void assignDriverTransitionsToDriverAssigned() {
        Delivery delivery = Delivery.builder()
                .id(500L).orderId(100L).customerId(10L).restaurantId(20L)
                .pickupAddress("100 Main St").deliveryAddress("742 Evergreen Terrace")
                .estimatedDeliveryMinutes(35).status(DeliveryStatus.CONFIRMED_WITH_ETA)
                .confirmedAt(LocalDateTime.now()).createdAt(LocalDateTime.now())
                .build();

        when(deliveryRepository.findById(500L)).thenReturn(Optional.of(delivery));
        when(deliveryRepository.save(delivery)).thenReturn(delivery);

        DeliveryResponse response = deliveryService.assignDriver(
                500L, new AssignDriverRequest("Alex Rider", "+1-555-0199"), owner);

        assertEquals(DeliveryStatus.DRIVER_ASSIGNED, response.status());
        assertEquals("Alex Rider", response.driverName());
    }
}
