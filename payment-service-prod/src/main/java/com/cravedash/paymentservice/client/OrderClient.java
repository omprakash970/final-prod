package com.cravedash.paymentservice.client;

import com.cravedash.paymentservice.exception.ApiException;
import com.cravedash.paymentservice.security.CurrentUser;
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

    /**
     * Fetches the order on behalf of the caller. The caller's identity headers are forwarded, so the
     * order service decides whether this caller may see the order (403 if not, 404 if it doesn't exist).
     */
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
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Unexpected response from order service");
        } catch (HttpServerErrorException | ResourceAccessException e) {
            throw ApiException.serviceUnavailable("Order service is unavailable, please try again later");
        }
    }
}
