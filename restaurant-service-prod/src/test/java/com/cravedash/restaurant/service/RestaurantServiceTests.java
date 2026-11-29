package com.cravedash.restaurant.service;

import com.cravedash.restaurant.dto.RestaurantRequest;
import com.cravedash.restaurant.dto.RestaurantResponse;
import com.cravedash.restaurant.entity.Restaurant;
import com.cravedash.restaurant.exception.ApiException;
import com.cravedash.restaurant.repository.RestaurantRepository;
import com.cravedash.restaurant.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RestaurantServiceTests {

    @Mock
    private RestaurantRepository repository;

    private RestaurantService service;
    private CurrentUser admin;

    @BeforeEach
    void setUp() {
        service = new RestaurantService(repository);
        admin = new CurrentUser(1L, "admin", CurrentUser.ROLE_ADMIN, null);
    }

    @Test
    void createRestaurant_trimsValuesAndDefaultsActiveToTrue() {
        RestaurantRequest request = new RestaurantRequest("  Pizza Place  ", "  Main Street  ", null, null);
        when(repository.save(any(Restaurant.class))).thenAnswer(invocation -> {
            Restaurant restaurant = invocation.getArgument(0);
            restaurant.setId(10L);
            return restaurant;
        });

        RestaurantResponse result = service.createRestaurant(request, admin);

        assertEquals(10L, result.id());
        assertEquals("Pizza Place", result.name());
        assertEquals("Main Street", result.address());
        assertTrue(result.active());
    }

    @Test
    void createRestaurant_requiresAuthentication() {
        CurrentUser anonymous = new CurrentUser(null, null, null, null);

        ApiException exception = assertThrows(ApiException.class,
                () -> service.createRestaurant(new RestaurantRequest("Cafe", "Road", null, true), anonymous));

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatus());
        verifyNoInteractions(repository);
    }

    @Test
    void updateRestaurant_allowsOwnerAndPreservesNullFields() {
        Restaurant restaurant = Restaurant.builder()
                .id(5L).name("Old").address("Old Address").phone("123")
                .active(true).build();
        CurrentUser owner = new CurrentUser(2L, "owner", CurrentUser.ROLE_OWNER, 5L);
        when(repository.findById(5L)).thenReturn(Optional.of(restaurant));
        when(repository.save(restaurant)).thenReturn(restaurant);

        RestaurantResponse result = service.updateRestaurant(5L,
                new RestaurantRequest("New", "New Address", null, null), owner);

        assertEquals("New", result.name());
        assertEquals("123", result.phone());
        assertTrue(result.active());
    }

    @Test
    void updateRestaurant_rejectsCustomer() {
        CurrentUser customer = new CurrentUser(3L, "customer", CurrentUser.ROLE_CUSTOMER, null);

        ApiException exception = assertThrows(ApiException.class,
                () -> service.updateRestaurant(5L,
                        new RestaurantRequest("New", "Address", null, null), customer));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
        verifyNoInteractions(repository);
    }

    @Test
    void getRestaurantById_returnsNotFoundForMissingRestaurant() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        ApiException exception = assertThrows(ApiException.class,
                () -> service.getRestaurantById(99L));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
    }

    @Test
    void getAllRestaurants_mapsEntitiesToResponses() {
        Restaurant restaurant = Restaurant.builder()
                .id(1L).name("Cafe").address("Road").phone("555").active(true).build();
        when(repository.findAll()).thenReturn(List.of(restaurant));

        List<RestaurantResponse> result = service.getAllRestaurants();

        assertEquals(1, result.size());
        assertEquals("Cafe", result.get(0).name());
    }
}
