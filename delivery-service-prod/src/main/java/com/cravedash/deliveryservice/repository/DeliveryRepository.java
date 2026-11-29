package com.cravedash.deliveryservice.repository;

import com.cravedash.deliveryservice.entity.Delivery;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DeliveryRepository extends JpaRepository<Delivery, Long> {

    Optional<Delivery> findByOrderId(Long orderId);

    boolean existsByOrderId(Long orderId);

    List<Delivery> findByCustomerId(Long customerId);

    List<Delivery> findByRestaurantId(Long restaurantId);
}
