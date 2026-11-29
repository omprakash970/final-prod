package com.cravedash.paymentservice.repository;

import com.cravedash.paymentservice.entity.Payment;
import com.cravedash.paymentservice.entity.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.Optional;


public interface PaymentRepository
        extends JpaRepository<Payment, Long> {

    /** Latest payment attempt for an order (an order can have a FAILED attempt followed by a retry). */
    Optional<Payment> findFirstByOrderIdOrderByIdDesc(Long orderId);

    boolean existsByOrderIdAndStatusIn(Long orderId, Collection<PaymentStatus> statuses);
}
