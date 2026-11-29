package com.cravedash.restaurant.controller;

import com.cravedash.restaurant.dto.MenuItemRequest;
import com.cravedash.restaurant.dto.MenuItemResponse;
import com.cravedash.restaurant.security.CurrentUser;
import com.cravedash.restaurant.service.MenuItemService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/restaurants")
public class MenuItemController {

    private final MenuItemService menuItemService;

    public MenuItemController(MenuItemService menuItemService) {
        this.menuItemService = menuItemService;
    }

    @PostMapping("/{restaurantId}/menu")
    public ResponseEntity<MenuItemResponse> addMenuItem(
            @PathVariable Long restaurantId,
            @Valid @RequestBody MenuItemRequest request,
            CurrentUser user) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(menuItemService.addMenuItem(restaurantId, request, user));
    }

    @GetMapping("/{restaurantId}/menu")
    public ResponseEntity<List<MenuItemResponse>> getRestaurantMenu(@PathVariable Long restaurantId) {
        return ResponseEntity.ok(menuItemService.getRestaurantMenu(restaurantId));
    }

    @GetMapping("/menu/{menuItemId}")
    public ResponseEntity<MenuItemResponse> getMenuItem(@PathVariable Long menuItemId) {
        return ResponseEntity.ok(menuItemService.getMenuItem(menuItemId));
    }

    @PutMapping("/menu/{menuItemId}")
    public ResponseEntity<MenuItemResponse> updateMenuItem(
            @PathVariable Long menuItemId,
            @Valid @RequestBody MenuItemRequest request,
            CurrentUser user) {
        return ResponseEntity.ok(menuItemService.updateMenuItem(menuItemId, request, user));
    }

    @DeleteMapping("/menu/{menuItemId}")
    public ResponseEntity<Void> deleteMenuItem(@PathVariable Long menuItemId, CurrentUser user) {
        menuItemService.deleteMenuItem(menuItemId, user);
        return ResponseEntity.noContent().build();
    }
}
