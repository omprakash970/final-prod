package com.cravedash.restaurant.service;

import com.cravedash.restaurant.dto.RestaurantRequest;
import com.cravedash.restaurant.dto.RestaurantResponse;
import com.cravedash.restaurant.entity.Restaurant;
import com.cravedash.restaurant.exception.ApiException;
import com.cravedash.restaurant.repository.RestaurantRepository;
import com.cravedash.restaurant.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class RestaurantService {

    private final RestaurantRepository restaurantRepository;

    public RestaurantService(RestaurantRepository restaurantRepository) {
        this.restaurantRepository = restaurantRepository;
    }

    @Transactional
    public RestaurantResponse createRestaurant(RestaurantRequest request, CurrentUser user) {
        requireAdmin(user);

        Restaurant restaurant = Restaurant.builder()
                .name(request.name().trim())
                .address(request.address().trim())
                .phone(request.phone())
                .active(request.active() == null ? Boolean.TRUE : request.active())
                .build();

        return RestaurantResponse.from(restaurantRepository.save(restaurant));
    }

    @Transactional(readOnly = true)
    public List<RestaurantResponse> getAllRestaurants() {
        return restaurantRepository.findAll().stream().map(RestaurantResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public RestaurantResponse getRestaurantById(Long id) {
        return RestaurantResponse.from(findOrThrow(id));
    }

    /** ADMIN, or the RESTAURANT_OWNER of this restaurant. Null phone/active keep their current value. */
    @Transactional
    public RestaurantResponse updateRestaurant(Long id, RestaurantRequest request, CurrentUser user) {
        user.requireAuthenticated();
        if (!user.isAdmin() && !user.ownsRestaurant(id)) {
            throw ApiException.forbidden("You can only modify your own restaurant");
        }

        Restaurant restaurant = findOrThrow(id);

        restaurant.setName(request.name().trim());
        restaurant.setAddress(request.address().trim());
        if (request.phone() != null) {
            restaurant.setPhone(request.phone());
        }
        if (request.active() != null) {
            restaurant.setActive(request.active());
        }

        return RestaurantResponse.from(restaurantRepository.save(restaurant));
    }

    @Transactional
    public void deleteRestaurant(Long id, CurrentUser user) {
        requireAdmin(user);
        restaurantRepository.delete(findOrThrow(id));
    }

    private Restaurant findOrThrow(Long id) {
        return restaurantRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Restaurant not found with id: " + id));
    }

    private void requireAdmin(CurrentUser user) {
        user.requireAuthenticated();
        if (!user.isAdmin()) {
            throw ApiException.forbidden("Only an ADMIN can perform this operation");
        }
    }
}
