package com.cravedash.paymentservice.service;

import com.cravedash.paymentservice.client.OrderClient;
import com.cravedash.paymentservice.client.OrderResponse;
import com.cravedash.paymentservice.dto.CreatePaymentRequest;
import com.cravedash.paymentservice.dto.PaymentResponse;
import com.cravedash.paymentservice.entity.Payment;
import com.cravedash.paymentservice.entity.PaymentStatus;
import com.cravedash.paymentservice.exception.ApiException;
import com.cravedash.paymentservice.repository.PaymentRepository;
import com.cravedash.paymentservice.security.CurrentUser;
import org.springframework.stereotype.Service;

import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final OrderClient orderClient;

    public PaymentService(
            PaymentRepository paymentRepository,
            OrderClient orderClient) {

        this.paymentRepository = paymentRepository;
        this.orderClient = orderClient;
    }

    /** CUSTOMER (own order) or ADMIN. The amount always comes from the order. */
    public PaymentResponse createPayment(CreatePaymentRequest request, CurrentUser user) {

        user.requireAuthenticated();
        if (!user.isAdmin() && !user.isCustomer()) {
            throw ApiException.forbidden("Only a CUSTOMER (or an ADMIN) can create payments");
        }

        // Order service enforces that this caller may access the order (403 / 404 propagate)
        OrderResponse order = orderClient.getOrder(request.orderId(), user);

        if ("CANCELLED".equals(order.status())) {
            throw ApiException.conflict("Cannot pay for a cancelled order");
        }

        if (order.totalAmount() == null) {
            throw ApiException.conflict("Order has no payable amount");
        }

        if (request.amount() != null && request.amount().compareTo(order.totalAmount()) != 0) {
            throw ApiException.badRequest(
                    "Amount " + request.amount().toPlainString()
                            + " does not match the order total " + order.totalAmount().toPlainString());
        }

        if (paymentRepository.existsByOrderIdAndStatusIn(
                order.id(), List.of(PaymentStatus.PENDING, PaymentStatus.SUCCESS))) {
            throw ApiException.conflict("A payment already exists for order " + order.id());
        }

        LocalDateTime now = LocalDateTime.now();

        Payment payment = Payment.builder()
                .orderId(order.id())
                .amount(order.totalAmount().setScale(2, RoundingMode.HALF_UP))
                .transactionId("TXN_" + UUID.randomUUID())
                .status(PaymentStatus.PENDING)
                .createdAt(now)
                .updatedAt(now)
                .build();

        return PaymentResponse.from(paymentRepository.save(payment));
    }

    public PaymentResponse getPayment(Long id, CurrentUser user) {

        user.requireAuthenticated();

        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Payment not found with id: " + id));

        assertCanSeeOrder(payment.getOrderId(), user);

        return PaymentResponse.from(payment);
    }

    /** Returns the latest payment attempt for the order. */
    public PaymentResponse getPaymentByOrder(Long orderId, CurrentUser user) {

        user.requireAuthenticated();

        assertCanSeeOrder(orderId, user);

        return paymentRepository.findFirstByOrderIdOrderByIdDesc(orderId)
                .map(PaymentResponse::from)
                .orElseThrow(() -> ApiException.notFound("Payment not found for order: " + orderId));
    }

    public List<PaymentResponse> getAllPayments(CurrentUser user) {

        requireAdmin(user);

        return paymentRepository.findAll().stream().map(PaymentResponse::from).toList();
    }

    /** ADMIN only (in a real system this is driven by the payment provider's callback). */
    public PaymentResponse updateStatus(Long id, PaymentStatus status, CurrentUser user) {

        requireAdmin(user);

        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Payment not found with id: " + id));

        if (!payment.getStatus().canTransitionTo(status)) {
            throw ApiException.conflict(
                    "Cannot change payment status from " + payment.getStatus() + " to " + status);
        }

        payment.setStatus(status);
        payment.setUpdatedAt(LocalDateTime.now());

        return PaymentResponse.from(paymentRepository.save(payment));
    }

    // ---------------------------------------------------------------- helpers

    private void assertCanSeeOrder(Long orderId, CurrentUser user) {
        if (!user.isAdmin()) {
            orderClient.getOrder(orderId, user);
        }
    }

    private void requireAdmin(CurrentUser user) {
        user.requireAuthenticated();
        if (!user.isAdmin()) {
            throw ApiException.forbidden("Only an ADMIN can perform this operation");
        }
    }
}
