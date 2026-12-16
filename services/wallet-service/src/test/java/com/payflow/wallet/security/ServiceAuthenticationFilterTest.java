package com.payflow.wallet.security;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ServiceAuthenticationFilterTest {

    private ServiceJwtService serviceJwtService;
    private ServiceAuthenticationFilter filter;
    private FilterChain filterChain;

    @BeforeEach
    void setUp() {
        serviceJwtService = mock(ServiceJwtService.class);
        filter = new ServiceAuthenticationFilter(serviceJwtService);
        filterChain = mock(FilterChain.class);
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldRejectMissingAuthorizationHeader() throws Exception {
        MockHttpServletRequest request =
                new MockHttpServletRequest("POST", "/internal/v1/wallets/101/debit");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, filterChain);

        assertEquals(401, response.getStatus());
        verifyNoInteractions(serviceJwtService);
        verifyNoInteractions(filterChain);
    }

    @Test
    void shouldRejectInvalidServiceToken() throws Exception {
        MockHttpServletRequest request =
                new MockHttpServletRequest("POST", "/internal/v1/wallets/101/debit");
        request.addHeader("Authorization", "Bearer invalid-token");

        MockHttpServletResponse response = new MockHttpServletResponse();

        when(serviceJwtService.validateWalletDebitToken("invalid-token"))
                .thenThrow(new IllegalArgumentException("Invalid token"));

        filter.doFilter(request, response, filterChain);

        assertEquals(401, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(filterChain);
    }

    @Test
    void shouldRejectExpiredServiceToken() throws Exception {
        MockHttpServletRequest request =
                new MockHttpServletRequest("POST", "/internal/v1/wallets/101/debit");
        request.addHeader("Authorization", "Bearer expired-token");

        MockHttpServletResponse response = new MockHttpServletResponse();

        when(serviceJwtService.validateWalletDebitToken("expired-token"))
                .thenThrow(new io.jsonwebtoken.ExpiredJwtException(
                        null, null, "Token expired"
                ));

        filter.doFilter(request, response, filterChain);

        assertEquals(401, response.getStatus());
        verifyNoInteractions(filterChain);
    }

    @Test
    void shouldRejectMalformedUserIdClaim() throws Exception {
        MockHttpServletRequest request =
                new MockHttpServletRequest("POST", "/internal/v1/wallets/101/debit");
        request.addHeader("Authorization", "Bearer malformed-user-token");

        MockHttpServletResponse response = new MockHttpServletResponse();

        when(serviceJwtService.validateWalletDebitToken("malformed-user-token"))
                .thenThrow(new IllegalArgumentException("Invalid userId"));

        filter.doFilter(request, response, filterChain);

        assertEquals(401, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(filterChain);
    }

    @Test
    void shouldContinueFilterChainForValidServiceToken() throws Exception {
        MockHttpServletRequest request =
                new MockHttpServletRequest("POST", "/internal/v1/wallets/101/debit");
        request.addHeader("Authorization", "Bearer valid-token");

        MockHttpServletResponse response = new MockHttpServletResponse();

        Claims claims = mock(Claims.class);

        when(serviceJwtService.validateWalletDebitToken("valid-token"))
                .thenReturn(claims);

        filter.doFilter(request, response, filterChain);

        assertEquals(200, response.getStatus());
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        assertSame(
                claims,
                SecurityContextHolder.getContext()
                        .getAuthentication().getPrincipal()
        );
        assertTrue(
                SecurityContextHolder.getContext().getAuthentication()
                        .getAuthorities()
                        .stream()
                        .anyMatch(authority ->
                                authority.getAuthority().equals("SCOPE_wallet:debit"))
        );

        verify(filterChain).doFilter(request, response);
    }


    @Test
    void shouldRejectNonBearerAuthorizationHeader() throws Exception {
        MockHttpServletRequest request =
                new MockHttpServletRequest(
                        "POST", "/internal/v1/wallets/101/debit"
                );
        request.addHeader("Authorization", "Basic invalid-token");

        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, filterChain);

        assertEquals(401, response.getStatus());
        verifyNoInteractions(serviceJwtService);
        verifyNoInteractions(filterChain);
    }

    @Test
    void shouldSkipPublicEndpoints() throws Exception {
        MockHttpServletRequest request =
                new MockHttpServletRequest(
                        "GET", "/api/v1/wallets/101"
                );

        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, filterChain);

        verifyNoInteractions(serviceJwtService);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldClearExistingSecurityContextWhenTokenIsInvalid()
            throws Exception {

        SecurityContextHolder.getContext().setAuthentication(
                org.springframework.security.authentication
                        .UsernamePasswordAuthenticationToken.authenticated(
                                "stale-user", null, java.util.List.of()
                        )
        );

        MockHttpServletRequest request =
                new MockHttpServletRequest(
                        "POST", "/internal/v1/wallets/101/debit"
                );
        request.addHeader("Authorization", "Bearer invalid-token");

        MockHttpServletResponse response = new MockHttpServletResponse();

        when(serviceJwtService.validateWalletDebitToken("invalid-token"))
                .thenThrow(new IllegalArgumentException("Invalid token"));

        filter.doFilter(request, response, filterChain);

        assertEquals(401, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(filterChain);
    }

}