package com.cravedash.apigatewaycravedash.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Set;

/**
 * Authenticates every request at the edge.
 *
 *  - Validates the Bearer JWT (signature + expiry).
 *  - Everything except POST /api/auth/login and POST /api/auth/register requires a valid token (401 otherwise).
 *  - Always strips client-supplied X-User-* headers and, for valid tokens, re-adds them from the verified
 *    claims so downstream services can authorize (roles / ownership) without trusting the client.
 */
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    static final String H_ID = "X-User-Id";
    static final String H_NAME = "X-User-Name";
    static final String H_ROLE = "X-User-Role";
    static final String H_RESTAURANT_ID = "X-Restaurant-Id";

    private static final Set<String> PUBLIC_POST_PATHS = Set.of("/api/auth/login", "/api/auth/register");

    private final SecretKey key;

    public JwtAuthenticationFilter(@Value("${jwt.secret}") String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public int getOrder() {
        return -100; // before routing filters (StripPrefix etc.)
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();

        // CORS preflight carries no credentials
        if (HttpMethod.OPTIONS.equals(request.getMethod())) {
            return chain.filter(exchange);
        }

        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        Claims claims = null;
        String failure = null;

        if (authHeader == null || authHeader.isBlank()) {
            failure = "Missing Authorization header";
        } else if (!authHeader.regionMatches(true, 0, "Bearer ", 0, 7)) {
            failure = "Authorization header must use the Bearer scheme";
        } else {
            try {
                claims = Jwts.parser()
                        .verifyWith(key)
                        .build()
                        .parseSignedClaims(authHeader.substring(7).trim())
                        .getPayload();
            } catch (ExpiredJwtException e) {
                failure = "Token has expired";
            } catch (JwtException | IllegalArgumentException e) {
                failure = "Invalid token";
            }
        }

        if (claims == null && !isPublic(request)) {
            return unauthorized(exchange, failure);
        }

        final Claims verified = claims;
        ServerHttpRequest mutated = request.mutate().headers(headers -> {
            headers.remove(H_ID);
            headers.remove(H_NAME);
            headers.remove(H_ROLE);
            headers.remove(H_RESTAURANT_ID);
            if (verified != null) {
                Object userId = verified.get("userId");
                Object restaurantId = verified.get("restaurantId");
                if (userId instanceof Number n) {
                    headers.set(H_ID, String.valueOf(n.longValue()));
                }
                if (verified.getSubject() != null) {
                    headers.set(H_NAME, verified.getSubject());
                }
                if (verified.get("role") != null) {
                    headers.set(H_ROLE, String.valueOf(verified.get("role")));
                }
                if (restaurantId instanceof Number n) {
                    headers.set(H_RESTAURANT_ID, String.valueOf(n.longValue()));
                }
            }
        }).build();

        return chain.filter(exchange.mutate().request(mutated).build());
    }

    private boolean isPublic(ServerHttpRequest request) {
        return HttpMethod.POST.equals(request.getMethod())
                && PUBLIC_POST_PATHS.contains(request.getPath().value());
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        var response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        response.getHeaders().set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");

        String json = "{\"timestamp\":\"" + Instant.now() + "\","
                + "\"status\":401,"
                + "\"error\":\"Unauthorized\","
                + "\"message\":\"" + escape(message) + "\","
                + "\"path\":\"" + escape(exchange.getRequest().getPath().value()) + "\"}";

        DataBuffer buffer = response.bufferFactory().wrap(json.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    private static String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
