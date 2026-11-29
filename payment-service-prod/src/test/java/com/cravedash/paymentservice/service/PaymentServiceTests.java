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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTests {

    @Mock private PaymentRepository paymentRepository;
    @Mock private OrderClient orderClient;

    private PaymentService paymentService;
    private final CurrentUser customer = new CurrentUser(7L, "customer", "CUSTOMER", null);
    private final CurrentUser admin = new CurrentUser(1L, "admin", "ADMIN", null);

    @BeforeEach
    void setUp() {
        paymentService = new PaymentService(paymentRepository, orderClient);
    }

    @Test
    void createPaymentUsesOrderAmountAndSavesPendingPayment() {
        OrderResponse order = new OrderResponse(42L, 7L, 3L, "CONFIRMED", new BigDecimal("125.5"));
        when(orderClient.getOrder(42L, customer)).thenReturn(order);
        when(paymentRepository.existsByOrderIdAndStatusIn(eq(42L), any())).thenReturn(false);
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> {
            Payment payment = invocation.getArgument(0);
            payment.setId(99L);
            return payment;
        });

        PaymentResponse response = paymentService.createPayment(new CreatePaymentRequest(42L, null), customer);

        assertEquals(42L, response.orderId());
        assertEquals(new BigDecimal("125.50"), response.amount());
        assertEquals(PaymentStatus.PENDING, response.status());
        assertTrue(response.transactionId().startsWith("TXN_"));
        verify(paymentRepository).save(any(Payment.class));
    }

    @Test
    void createPaymentRejectsUnauthenticatedCaller() {
        ApiException exception = assertThrows(ApiException.class,
                () -> paymentService.createPayment(new CreatePaymentRequest(42L, null),
                        new CurrentUser(null, null, null, null)));

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatus());
        verify(orderClient, never()).getOrder(any(), any());
    }

    @Test
    void createPaymentRejectsAmountDifferentFromOrderTotal() {
        when(orderClient.getOrder(42L, customer))
                .thenReturn(new OrderResponse(42L, 7L, 3L, "CONFIRMED", new BigDecimal("100.00")));

        ApiException exception = assertThrows(ApiException.class,
                () -> paymentService.createPayment(new CreatePaymentRequest(42L, new BigDecimal("90.00")), customer));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void createPaymentRejectsCancelledOrder() {
        when(orderClient.getOrder(42L, customer))
                .thenReturn(new OrderResponse(42L, 7L, 3L, "CANCELLED", new BigDecimal("100.00")));

        ApiException exception = assertThrows(ApiException.class,
                () -> paymentService.createPayment(new CreatePaymentRequest(42L, null), customer));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
    }

    @Test
    void getPaymentForAdminDoesNotCallOrderService() {
        when(paymentRepository.findById(10L)).thenReturn(Optional.of(payment(10L, 42L, PaymentStatus.PENDING)));

        PaymentResponse response = paymentService.getPayment(10L, admin);

        assertEquals(42L, response.orderId());
        verify(orderClient, never()).getOrder(any(), any());
    }

    @Test
    void getPaymentVerifiesCustomerOrderAccess() {
        when(paymentRepository.findById(10L)).thenReturn(Optional.of(payment(10L, 42L, PaymentStatus.PENDING)));
        when(orderClient.getOrder(42L, customer)).thenReturn(
                new OrderResponse(42L, 7L, 3L, "CONFIRMED", new BigDecimal("100.00")));

        paymentService.getPayment(10L, customer);

        verify(orderClient).getOrder(42L, customer);
    }

    @Test
    void getAllPaymentsRequiresAdmin() {
        ApiException exception = assertThrows(ApiException.class,
                () -> paymentService.getAllPayments(customer));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
        verify(paymentRepository, never()).findAll();
    }

    @Test
    void updateStatusSavesValidTransition() {
        Payment payment = payment(10L, 42L, PaymentStatus.PENDING);
        when(paymentRepository.findById(10L)).thenReturn(Optional.of(payment));
        when(paymentRepository.save(payment)).thenReturn(payment);

        PaymentResponse response = paymentService.updateStatus(10L, PaymentStatus.SUCCESS, admin);

        assertEquals(PaymentStatus.SUCCESS, response.status());
        assertTrue(payment.getUpdatedAt().isBefore(LocalDateTime.now().plusSeconds(1)));
        verify(paymentRepository).save(payment);
    }

    @Test
    void updateStatusRejectsInvalidTransition() {
        Payment payment = payment(10L, 42L, PaymentStatus.REFUNDED);
        when(paymentRepository.findById(10L)).thenReturn(Optional.of(payment));

        ApiException exception = assertThrows(ApiException.class,
                () -> paymentService.updateStatus(10L, PaymentStatus.SUCCESS, admin));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void getPaymentByOrderReturnsLatestPayment() {
        Payment payment = payment(10L, 42L, PaymentStatus.SUCCESS);
        when(orderClient.getOrder(42L, customer)).thenReturn(
                new OrderResponse(42L, 7L, 3L, "CONFIRMED", new BigDecimal("100.00")));
        when(paymentRepository.findFirstByOrderIdOrderByIdDesc(42L)).thenReturn(Optional.of(payment));

        PaymentResponse response = paymentService.getPaymentByOrder(42L, customer);

        assertEquals(10L, response.id());
        assertEquals(PaymentStatus.SUCCESS, response.status());
    }

    private Payment payment(Long id, Long orderId, PaymentStatus status) {
        LocalDateTime now = LocalDateTime.now();
        return Payment.builder()
                .id(id)
                .orderId(orderId)
                .amount(new BigDecimal("100.00"))
                .transactionId("TXN_TEST")
                .status(status)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }
}
