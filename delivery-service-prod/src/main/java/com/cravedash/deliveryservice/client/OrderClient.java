package com.cravedash.deliveryservice.client;

import com.cravedash.deliveryservice.exception.ApiException;
import com.cravedash.deliveryservice.security.CurrentUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;

@Component
public class OrderClient {

    private final RestClient restClient;

    public OrderClient(@Value("${order.service.url}") String baseUrl) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(3))
                .build();

        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(5));

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    public OrderResponse getOrder(Long orderId, CurrentUser user) {
        try {
            OrderResponse order = restClient.get()
                    .uri("/orders/{id}", orderId)
                    .headers(headers -> user.toHeaders().forEach(headers::set))
                    .retrieve()
                    .body(OrderResponse.class);

            if (order == null) {
                throw ApiException.notFound("Order not found with id: " + orderId);
            }
            return order;
        } catch (HttpClientErrorException e) {
            return mapClientError(e, orderId);
        } catch (HttpServerErrorException | ResourceAccessException e) {
            throw ApiException.serviceUnavailable("Order service is unavailable, please try again later");
        }
    }

    public List<OrderResponse> getRestaurantOrders(Long restaurantId, CurrentUser user) {
        try {
            OrderResponse[] orders = restClient.get()
                    .uri("/orders/restaurant/{restaurantId}", restaurantId)
                    .headers(headers -> user.toHeaders().forEach(headers::set))
                    .retrieve()
                    .body(OrderResponse[].class);

            return orders == null ? List.of() : Arrays.asList(orders);
        } catch (HttpClientErrorException e) {
            int code = e.getStatusCode().value();
            if (code == HttpStatus.FORBIDDEN.value()) {
                throw ApiException.forbidden("You can only view orders of your own restaurant");
            }
            if (code == HttpStatus.UNAUTHORIZED.value()) {
                throw ApiException.unauthorized("Authentication required");
            }
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Unexpected response from order service");
        } catch (HttpServerErrorException | ResourceAccessException e) {
            throw ApiException.serviceUnavailable("Order service is unavailable, please try again later");
        }
    }

    public OrderResponse updateOrderStatus(Long orderId, String status, CurrentUser user) {
        try {
            OrderResponse updated = restClient.patch()
                    .uri(uriBuilder -> uriBuilder
                            .path("/orders/{id}/status")
                            .queryParam("status", status)
                            .build(orderId))
                    .headers(headers -> user.toHeaders().forEach(headers::set))
                    .retrieve()
                    .body(OrderResponse.class);

            if (updated == null) {
                throw ApiException.notFound("Order not found with id: " + orderId);
            }
            return updated;
        } catch (HttpClientErrorException e) {
            return mapClientError(e, orderId);
        } catch (HttpServerErrorException | ResourceAccessException e) {
            throw ApiException.serviceUnavailable("Order service is unavailable, please try again later");
        }
    }

    private OrderResponse mapClientError(HttpClientErrorException e, Long orderId) {
        int code = e.getStatusCode().value();
        if (code == HttpStatus.NOT_FOUND.value()) {
            throw ApiException.notFound("Order not found with id: " + orderId);
        }
        if (code == HttpStatus.FORBIDDEN.value()) {
            throw ApiException.forbidden("You do not have access to this order");
        }
        if (code == HttpStatus.UNAUTHORIZED.value()) {
            throw ApiException.unauthorized("Authentication required");
        }
        if (code == HttpStatus.CONFLICT.value()) {
            throw ApiException.conflict("Order status transition conflict for order: " + orderId);
        }
        throw new ApiException(HttpStatus.BAD_GATEWAY, "Unexpected response from order service");
    }
}
