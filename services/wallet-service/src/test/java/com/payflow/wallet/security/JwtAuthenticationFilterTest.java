package com.payflow.wallet.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtAuthenticationFilterTest {

    private JwtService jwtService;
    private JwtAuthenticationFilter filter;
    private FilterChain filterChain;

    private static final String TOKEN = "test-access-token";

    @BeforeEach
    void setUp() {
        jwtService = mock(JwtService.class);
        filter = new JwtAuthenticationFilter(jwtService);
        filterChain = mock(FilterChain.class);

        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletRequest publicRequest() {
        MockHttpServletRequest request =
                new MockHttpServletRequest("GET", "/api/v1/wallets/101");

        request.addHeader("Authorization", "Bearer " + TOKEN);
        return request;
    }

    @Test
    void shouldRejectMissingAuthorizationHeader() throws Exception {
        MockHttpServletRequest request =
                new MockHttpServletRequest("GET", "/api/v1/wallets/101");

        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, filterChain);

        assertEquals(401, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());

        verifyNoInteractions(jwtService);
        verifyNoInteractions(filterChain);
    }

    @Test
    void shouldRejectRefreshToken() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.isAccessToken(TOKEN)).thenReturn(false);

        filter.doFilter(
                publicRequest(), response, filterChain
        );

        assertEquals(401, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());

        verify(jwtService).isAccessToken(TOKEN);
        verify(jwtService, never()).extractUserId(TOKEN);
        verifyNoInteractions(filterChain);
    }

    @Test
    void shouldRejectExpiredToken() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.isAccessToken(TOKEN))
                .thenThrow(new JwtException("Token expired"));

        filter.doFilter(
                publicRequest(), response, filterChain
        );

        assertEquals(401, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());

        verifyNoInteractions(filterChain);
    }

    @Test
    void shouldRejectMalformedUserIdClaim() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.isAccessToken(TOKEN)).thenReturn(true);
        when(jwtService.extractUserId(TOKEN))
                .thenThrow(new IllegalArgumentException("Invalid userId"));

        filter.doFilter(
                publicRequest(), response, filterChain
        );

        assertEquals(401, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());

        verifyNoInteractions(filterChain);
    }

    @Test
    void shouldRejectNullUserId() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.isAccessToken(TOKEN)).thenReturn(true);
        when(jwtService.extractUserId(TOKEN)).thenReturn(null);

        filter.doFilter(
                publicRequest(), response, filterChain
        );

        assertEquals(401, response.getStatus());
        verifyNoInteractions(filterChain);
    }

    @Test
    void shouldRejectZeroUserId() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.isAccessToken(TOKEN)).thenReturn(true);
        when(jwtService.extractUserId(TOKEN)).thenReturn(0L);

        filter.doFilter(
                publicRequest(), response, filterChain
        );

        assertEquals(401, response.getStatus());
        verifyNoInteractions(filterChain);
    }

    @Test
    void shouldRejectNegativeUserId() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.isAccessToken(TOKEN)).thenReturn(true);
        when(jwtService.extractUserId(TOKEN)).thenReturn(-101L);

        filter.doFilter(
                publicRequest(), response, filterChain
        );

        assertEquals(401, response.getStatus());
        verifyNoInteractions(filterChain);
    }

    @Test
    void shouldAuthenticateValidAccessToken() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.isAccessToken(TOKEN)).thenReturn(true);
        when(jwtService.extractUserId(TOKEN)).thenReturn(101L);
        when(jwtService.extractPublicUserId(TOKEN)).thenReturn(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"));

        filter.doFilter(
                publicRequest(), response, filterChain
        );

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        assertNotNull(authentication);
        assertInstanceOf(AuthenticatedUser.class, authentication.getPrincipal());
        AuthenticatedUser principal = (AuthenticatedUser) authentication.getPrincipal();
        assertEquals(101L, principal.userId());
        assertEquals(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"), principal.publicUserId());
        assertTrue(authentication.isAuthenticated());

        verify(filterChain).doFilter(
                any(MockHttpServletRequest.class),
                any(MockHttpServletResponse.class)
        );
    }

    @Test
    void shouldSkipInternalWalletEndpoints() throws Exception {
        MockHttpServletRequest request =
                new MockHttpServletRequest(
                        "POST",
                        "/internal/v1/wallets/101/debit"
                );

        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, filterChain);

        verifyNoInteractions(jwtService);
        verify(filterChain).doFilter(request, response);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }
}
