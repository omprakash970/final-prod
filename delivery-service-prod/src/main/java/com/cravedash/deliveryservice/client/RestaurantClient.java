package com.cravedash.deliveryservice.client;

import com.cravedash.deliveryservice.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Component
public class RestaurantClient {

    private final RestClient restClient;

    public RestaurantClient(@Value("${restaurant.service.url}") String baseUrl) {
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

    public RestaurantResponse getRestaurant(Long restaurantId) {
        try {
            RestaurantResponse restaurant = restClient.get()
                    .uri("/restaurants/{id}", restaurantId)
                    .retrieve()
                    .body(RestaurantResponse.class);

            if (restaurant == null) {
                throw ApiException.notFound("Restaurant not found: " + restaurantId);
            }
            return restaurant;
        } catch (HttpClientErrorException.NotFound e) {
            throw ApiException.notFound("Restaurant not found: " + restaurantId);
        } catch (HttpClientErrorException | HttpServerErrorException | ResourceAccessException e) {
            throw ApiException.serviceUnavailable("Restaurant service is unavailable, please try again later");
        }
    }
}
