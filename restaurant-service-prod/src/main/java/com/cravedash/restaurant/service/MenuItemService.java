package com.cravedash.restaurant.service;

import com.cravedash.restaurant.dto.MenuItemRequest;
import com.cravedash.restaurant.dto.MenuItemResponse;
import com.cravedash.restaurant.entity.MenuItem;
import com.cravedash.restaurant.entity.Restaurant;
import com.cravedash.restaurant.exception.ApiException;
import com.cravedash.restaurant.repository.MenuItemRepository;
import com.cravedash.restaurant.repository.RestaurantRepository;
import com.cravedash.restaurant.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class MenuItemService {

    private final MenuItemRepository menuItemRepository;
    private final RestaurantRepository restaurantRepository;

    public MenuItemService(
            MenuItemRepository menuItemRepository,
            RestaurantRepository restaurantRepository) {

        this.menuItemRepository = menuItemRepository;
        this.restaurantRepository = restaurantRepository;
    }

    @Transactional
    public MenuItemResponse addMenuItem(Long restaurantId, MenuItemRequest request, CurrentUser user) {
        requireCanManage(user, restaurantId);

        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> ApiException.notFound("Restaurant not found with id: " + restaurantId));

        MenuItem menuItem = MenuItem.builder()
                .name(request.name().trim())
                .description(request.description())
                .price(request.price())
                .available(request.available() == null ? Boolean.TRUE : request.available())
                .restaurant(restaurant)
                .build();

        return MenuItemResponse.from(menuItemRepository.save(menuItem));
    }

    @Transactional(readOnly = true)
    public List<MenuItemResponse> getRestaurantMenu(Long restaurantId) {
        if (!restaurantRepository.existsById(restaurantId)) {
            throw ApiException.notFound("Restaurant not found with id: " + restaurantId);
        }

        return menuItemRepository.findByRestaurantId(restaurantId).stream()
                .map(MenuItemResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public MenuItemResponse getMenuItem(Long menuItemId) {
        return MenuItemResponse.from(findOrThrow(menuItemId));
    }

    /** Null description/available keep their current value. */
    @Transactional
    public MenuItemResponse updateMenuItem(Long menuItemId, MenuItemRequest request, CurrentUser user) {
        MenuItem menuItem = findOrThrow(menuItemId);
        requireCanManage(user, menuItem.getRestaurant().getId());

        menuItem.setName(request.name().trim());
        menuItem.setPrice(request.price());
        if (request.description() != null) {
            menuItem.setDescription(request.description());
        }
        if (request.available() != null) {
            menuItem.setAvailable(request.available());
        }

        return MenuItemResponse.from(menuItemRepository.save(menuItem));
    }

    @Transactional
    public void deleteMenuItem(Long menuItemId, CurrentUser user) {
        MenuItem menuItem = findOrThrow(menuItemId);
        requireCanManage(user, menuItem.getRestaurant().getId());
        menuItemRepository.delete(menuItem);
    }

    private MenuItem findOrThrow(Long menuItemId) {
        return menuItemRepository.findById(menuItemId)
                .orElseThrow(() -> ApiException.notFound("Menu item not found with id: " + menuItemId));
    }

    private void requireCanManage(CurrentUser user, Long restaurantId) {
        user.requireAuthenticated();
        if (!user.isAdmin() && !user.ownsRestaurant(restaurantId)) {
            throw ApiException.forbidden("You can only manage the menu of your own restaurant");
        }
    }
}
