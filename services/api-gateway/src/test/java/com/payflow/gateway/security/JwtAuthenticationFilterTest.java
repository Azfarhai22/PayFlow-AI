package com.payflow.gateway.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class JwtAuthenticationFilterTest {

    @Mock
    private JwtService jwtService;

    @Mock
    private GatewayFilterChain filterChain;

    @InjectMocks
    private JwtAuthenticationFilter jwtAuthenticationFilter;


    @Test
    void shouldAllowLoginWithoutAccessToken(){
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/v1/auth/login").build()
        );
        when(filterChain.filter(any()))
                .thenReturn(Mono.empty());

        jwtAuthenticationFilter.filter(exchange, filterChain).block();

        assertNull(exchange.getResponse().getStatusCode());

        verify(filterChain).filter(exchange);
        verifyNoInteractions(jwtService);

    }

    @Test
    void shouldRejectRequestWithoutAccessToken() {

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/auth/profile").build()
        );

        jwtAuthenticationFilter.filter(exchange, filterChain).block();

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exchange.getResponse().getStatusCode()
        );

        verifyNoInteractions(jwtService);
        verifyNoInteractions(filterChain);
    }

    @Test
    void shouldRejectInvalidToken() {

        when(jwtService.isAccessToken("invalid-token"))
                .thenThrow(new IllegalArgumentException("Invalid token"));

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/auth/profile")
                        .header("Authorization", "Bearer invalid-token")
                        .build()
        );

        jwtAuthenticationFilter.filter(exchange, filterChain).block();

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exchange.getResponse().getStatusCode()
        );

        verify(jwtService).isAccessToken("invalid-token");
        verifyNoInteractions(filterChain);
    }

    @Test
    void shouldRejectExpiredToken() {

        when(jwtService.isAccessToken("expired-token"))
                .thenThrow(new io.jsonwebtoken.ExpiredJwtException(
                        null, null, "Token expired"
                ));

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/auth/profile")
                        .header("Authorization", "Bearer expired-token")
                        .build()
        );

        jwtAuthenticationFilter.filter(exchange, filterChain).block();

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exchange.getResponse().getStatusCode()
        );

        verify(jwtService).isAccessToken("expired-token");
        verifyNoInteractions(filterChain);
    }

    @Test
    void shouldRejectRefreshToken() {

        when(jwtService.isAccessToken("refresh-token"))
                .thenReturn(false);

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/auth/profile")
                        .header("Authorization", "Bearer refresh-token")
                        .build()
        );

        jwtAuthenticationFilter.filter(exchange, filterChain).block();

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exchange.getResponse().getStatusCode()
        );

        verify(jwtService).isAccessToken("refresh-token");
        verifyNoInteractions(filterChain);
    }

    @Test
    void shouldAllowRequestWithValidAccessToken() {

        when(jwtService.isAccessToken("valid-access-token"))
                .thenReturn(true);

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/auth/profile")
                        .header("Authorization", "Bearer valid-access-token")
                        .build()
        );
        when(filterChain.filter(any()))
                .thenReturn(Mono.empty());

        jwtAuthenticationFilter.filter(exchange, filterChain).block();

        assertNull(exchange.getResponse().getStatusCode());

        verify(jwtService).isAccessToken("valid-access-token");
        verify(filterChain).filter(exchange);
    }

    @Test
    void shouldRejectRequestWithBasicAuthorization() {

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/auth/profile")
                        .header("Authorization", "Basic dXNlcjpwYXNz")
                        .build()
        );

        jwtAuthenticationFilter.filter(exchange, filterChain).block();

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exchange.getResponse().getStatusCode()
        );

        verifyNoInteractions(jwtService);
        verifyNoInteractions(filterChain);
    }

    @Test
    void shouldRejectEmptyBearerToken() {

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/auth/profile")
                        .header("Authorization", "Bearer ")
                        .build()
        );

        jwtAuthenticationFilter.filter(exchange, filterChain).block();

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exchange.getResponse().getStatusCode()
        );

        verifyNoInteractions(jwtService);
        verifyNoInteractions(filterChain);
    }

    @Test
    void shouldAllowRegisterWithoutAccessToken() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/v1/auth/register").build()
        );

        when(filterChain.filter(any()))
                .thenReturn(Mono.empty());

        jwtAuthenticationFilter.filter(exchange, filterChain).block();

        verify(filterChain).filter(exchange);
        verifyNoInteractions(jwtService);
    }

    @Test
    void shouldAllowRefreshWithoutAccessToken() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/v1/auth/refresh").build()
        );

        when(filterChain.filter(any()))
                .thenReturn(Mono.empty());

        jwtAuthenticationFilter.filter(exchange, filterChain).block();

        verify(filterChain).filter(exchange);
        verifyNoInteractions(jwtService);
    }

    @Test
    void shouldAllowLogoutWithoutAccessToken() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/v1/auth/logout").build()
        );

        when(filterChain.filter(any()))
                .thenReturn(Mono.empty());

        jwtAuthenticationFilter.filter(exchange, filterChain).block();

        verify(filterChain).filter(exchange);
        verifyNoInteractions(jwtService);
    }

}
