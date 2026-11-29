package com.cravedash.orderservice.service;

import com.cravedash.orderservice.client.MenuItemResponse;
import com.cravedash.orderservice.client.RestaurantClient;
import com.cravedash.orderservice.client.RestaurantResponse;
import com.cravedash.orderservice.dto.CreateOrderRequest;
import com.cravedash.orderservice.dto.OrderItemRequest;
import com.cravedash.orderservice.dto.OrderResponse;
import com.cravedash.orderservice.entity.Order;
import com.cravedash.orderservice.entity.OrderStatus;
import com.cravedash.orderservice.exception.ApiException;
import com.cravedash.orderservice.repository.OrderRepository;
import com.cravedash.orderservice.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private RestaurantClient restaurantClient;

    private OrderMapper orderMapper;
    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderMapper = new OrderMapper();
        orderService = new OrderService(orderRepository, restaurantClient, orderMapper);
    }

    @Test
    void createOrderCalculatesTotalAndSavesOrder() {
        CurrentUser customer = new CurrentUser(10L, "customer", "CUSTOMER", null);
        CreateOrderRequest request = new CreateOrderRequest(
                10L, 20L, "221B Baker Street, Apt 4B", List.of(new OrderItemRequest(30L, 2)));

        when(restaurantClient.getRestaurant(20L))
                .thenReturn(new RestaurantResponse(20L, "Pizza Place", "Main Street", "123", true));
        when(restaurantClient.getMenuItem(30L))
                .thenReturn(new MenuItemResponse(30L, 20L, "Pizza", "Large", new BigDecimal("12.345"), true));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(100L);
            return order;
        });

        OrderResponse response = orderService.createOrder(request, customer);

        assertEquals(100L, response.id());
        assertEquals(10L, response.customerId());
        assertEquals("221B Baker Street, Apt 4B", response.deliveryAddress());
        assertEquals(new BigDecimal("24.70"), response.totalAmount());
        assertEquals(1, response.items().size());
        assertEquals(new BigDecimal("12.35"), response.items().get(0).unitPrice());
        verify(orderRepository).save(any(Order.class));
    }

    @Test
    void createOrderRejectsInactiveRestaurant() {
        CurrentUser customer = new CurrentUser(10L, "customer", "CUSTOMER", null);
        CreateOrderRequest request = new CreateOrderRequest(
                null, 20L, "221B Baker Street, Apt 4B", List.of(new OrderItemRequest(30L, 1)));

        when(restaurantClient.getRestaurant(20L))
                .thenReturn(new RestaurantResponse(20L, "Closed", "Main Street", "123", false));

        ApiException exception = assertThrows(ApiException.class,
                () -> orderService.createOrder(request, customer));

        assertEquals(org.springframework.http.HttpStatus.CONFLICT, exception.getStatus());
        assertTrue(exception.getMessage().contains("not accepting orders"));
    }

    @Test
    void anonymousUserCannotCreateOrder() {
        CreateOrderRequest request = new CreateOrderRequest(
                null, 20L, "221B Baker Street, Apt 4B", List.of(new OrderItemRequest(30L, 1)));

        ApiException exception = assertThrows(ApiException.class,
                () -> orderService.createOrder(request,
                        new CurrentUser(null, null, null, null)));

        assertEquals(org.springframework.http.HttpStatus.UNAUTHORIZED, exception.getStatus());
    }

    @Test
    void customerCanOnlyViewOwnOrder() {
        CurrentUser customer = new CurrentUser(10L, "customer", "CUSTOMER", null);
        Order order = Order.builder()
                .id(100L).customerId(11L).restaurantId(20L)
                .status(OrderStatus.CREATED).totalAmount(BigDecimal.ZERO).build();
        when(orderRepository.findById(100L)).thenReturn(Optional.of(order));

        ApiException exception = assertThrows(ApiException.class,
                () -> orderService.getOrder(100L, customer));

        assertEquals(org.springframework.http.HttpStatus.FORBIDDEN, exception.getStatus());
    }

    @Test
    void updateStatusTransitionsCreatedOrderToConfirmed() {
        CurrentUser owner = new CurrentUser(5L, "owner", "RESTAURANT_OWNER", 20L);
        Order order = Order.builder()
                .id(100L).customerId(10L).restaurantId(20L)
                .status(OrderStatus.CREATED).totalAmount(new BigDecimal("24.69")).build();
        when(orderRepository.findById(100L)).thenReturn(Optional.of(order));
        when(orderRepository.save(order)).thenReturn(order);

        OrderResponse response = orderService.updateStatus(100L, OrderStatus.CONFIRMED, owner);

        assertEquals(OrderStatus.CONFIRMED, response.status());
        verify(orderRepository).save(order);
    }

    @Test
    void invalidStatusTransitionIsRejected() {
        CurrentUser admin = new CurrentUser(1L, "admin", "ADMIN", null);
        Order order = Order.builder()
                .id(100L).customerId(10L).restaurantId(20L)
                .status(OrderStatus.DELIVERED).totalAmount(BigDecimal.ZERO).build();
        when(orderRepository.findById(100L)).thenReturn(Optional.of(order));

        ApiException exception = assertThrows(ApiException.class,
                () -> orderService.updateStatus(100L, OrderStatus.CONFIRMED, admin));

        assertEquals(org.springframework.http.HttpStatus.CONFLICT, exception.getStatus());
    }
}
