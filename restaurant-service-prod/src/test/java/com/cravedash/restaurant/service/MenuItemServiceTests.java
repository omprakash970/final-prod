package com.cravedash.restaurant.service;

import com.cravedash.restaurant.dto.MenuItemRequest;
import com.cravedash.restaurant.dto.MenuItemResponse;
import com.cravedash.restaurant.entity.MenuItem;
import com.cravedash.restaurant.entity.Restaurant;
import com.cravedash.restaurant.exception.ApiException;
import com.cravedash.restaurant.repository.MenuItemRepository;
import com.cravedash.restaurant.repository.RestaurantRepository;
import com.cravedash.restaurant.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MenuItemServiceTests {

    @Mock
    private MenuItemRepository menuRepository;
    @Mock
    private RestaurantRepository restaurantRepository;

    private MenuItemService service;

    @BeforeEach
    void setUp() {
        service = new MenuItemService(menuRepository, restaurantRepository);
    }

    @Test
    void addMenuItem_allowsOwnerAndDefaultsAvailableToTrue() {
        Restaurant restaurant = Restaurant.builder().id(7L).name("Cafe").address("Road").active(true).build();
        CurrentUser owner = new CurrentUser(2L, "owner", CurrentUser.ROLE_OWNER, 7L);
        when(restaurantRepository.findById(7L)).thenReturn(Optional.of(restaurant));
        when(menuRepository.save(any(MenuItem.class))).thenAnswer(invocation -> {
            MenuItem item = invocation.getArgument(0);
            item.setId(12L);
            return item;
        });

        MenuItemResponse result = service.addMenuItem(7L,
                new MenuItemRequest("  Burger  ", "Tasty", new BigDecimal("9.99"), null), owner);

        assertEquals("Burger", result.name());
        assertEquals(new BigDecimal("9.99"), result.price());
        assertTrue(result.available());
    }

    @Test
    void addMenuItem_rejectsCustomer() {
        CurrentUser customer = new CurrentUser(3L, "customer", CurrentUser.ROLE_CUSTOMER, null);

        ApiException exception = assertThrows(ApiException.class,
                () -> service.addMenuItem(7L,
                        new MenuItemRequest("Burger", null, new BigDecimal("9.99"), true), customer));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
        verifyNoInteractions(restaurantRepository, menuRepository);
    }

    @Test
    void updateMenuItem_preservesNullDescriptionAndAvailability() {
        Restaurant restaurant = Restaurant.builder().id(7L).build();
        MenuItem item = MenuItem.builder().id(12L).name("Old").description("Keep me")
                .price(new BigDecimal("5.00")).available(true).restaurant(restaurant).build();
        CurrentUser owner = new CurrentUser(2L, "owner", CurrentUser.ROLE_OWNER, 7L);
        when(menuRepository.findById(12L)).thenReturn(Optional.of(item));
        when(menuRepository.save(item)).thenReturn(item);

        MenuItemResponse result = service.updateMenuItem(12L,
                new MenuItemRequest("New", null, new BigDecimal("6.50"), null), owner);

        assertEquals("New", result.name());
        assertEquals("Keep me", result.description());
        assertTrue(result.available());
    }

    @Test
    void getRestaurantMenu_returnsNotFoundWhenRestaurantMissing() {
        when(restaurantRepository.existsById(99L)).thenReturn(false);

        ApiException exception = assertThrows(ApiException.class,
                () -> service.getRestaurantMenu(99L));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
    }

    @Test
    void getRestaurantMenu_returnsMenuItems() {
        Restaurant restaurant = Restaurant.builder().id(7L).build();
        MenuItem item = MenuItem.builder().id(12L).name("Pizza").description("Cheese")
                .price(new BigDecimal("8.00")).available(true).restaurant(restaurant).build();
        when(restaurantRepository.existsById(7L)).thenReturn(true);
        when(menuRepository.findByRestaurantId(7L)).thenReturn(List.of(item));

        List<MenuItemResponse> result = service.getRestaurantMenu(7L);

        assertEquals(1, result.size());
        assertEquals("Pizza", result.get(0).name());
    }
}
