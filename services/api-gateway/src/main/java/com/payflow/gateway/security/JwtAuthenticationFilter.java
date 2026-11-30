package com.payflow.gateway.security;

import io.jsonwebtoken.JwtException;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;

@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    private final JwtService jwtService;
    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    private static final List<String> PUBLIC_PATHS =  List.of(
            "/api/v1/auth/register",
            "/api/v1/auth/login",
            "/api/v1/auth/refresh",
            "/api/v1/auth/logout"
    );

    @Override
    public int getOrder() {
        return -1;
    }

    @Override
    public Mono<Void> filter(
            ServerWebExchange exchange,
            GatewayFilterChain chain) {
        String path = exchange.getRequest()
                .getURI()
                .getPath();

        if (PUBLIC_PATHS.contains(path)) {
            return chain.filter(exchange);
        }
        String authHeader = exchange.getRequest()
                .getHeaders()
                .getFirst("Authorization");

        if (authHeader == null
                || !authHeader.startsWith("Bearer ")
                || authHeader.substring(7).isBlank()) {
            exchange.getResponse().setStatusCode(
                    HttpStatus.UNAUTHORIZED
            );
            return exchange.getResponse().setComplete();
        }
        String token = authHeader.substring(7);

        try {
            if (!jwtService.isAccessToken(token)) {
                exchange.getResponse().setStatusCode(
                        HttpStatus.UNAUTHORIZED
                );
                return exchange.getResponse().setComplete();
            }
        } catch(JwtException | IllegalArgumentException exception){
                exchange.getResponse().setStatusCode(
                        HttpStatus.UNAUTHORIZED
                );
                return exchange.getResponse().setComplete();
            }

        return chain.filter(exchange);
    }
}
