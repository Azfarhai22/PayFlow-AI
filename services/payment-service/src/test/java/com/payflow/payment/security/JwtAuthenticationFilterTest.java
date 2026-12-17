package com.payflow.payment.security;

import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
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

    @BeforeEach
    void setUp() {
        jwtService = mock(JwtService.class);
        filter = new JwtAuthenticationFilter(jwtService);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldRejectRequestWithoutAuthorizationHeader() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        verifyNoInteractions(jwtService);
    }

    @Test
    void shouldRejectInvalidAuthorizationHeader() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Basic token");

        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
        verifyNoInteractions(jwtService);
    }

    @Test
    void shouldRejectRefreshToken() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer refresh-token");

        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.isAccessToken("refresh-token")).thenReturn(false);

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
        verify(jwtService).isAccessToken("refresh-token");
        verify(jwtService, never()).extractUserId(anyString());
    }

    @Test
    void shouldClearSecurityContextWhenRefreshTokenIsRejected() throws Exception {
        Authentication existingAuthentication =
                mock(Authentication.class);

        SecurityContextHolder.getContext()
                .setAuthentication(existingAuthentication);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer refresh-token");

        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.isAccessToken("refresh-token")).thenReturn(false);

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void shouldRejectInvalidJwt() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer invalid-token");

        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.isAccessToken("invalid-token"))
                .thenThrow(new JwtException("Invalid token"));

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void shouldRejectInvalidUserId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer access-token");

        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.isAccessToken("access-token")).thenReturn(true);
        when(jwtService.extractUserId("access-token")).thenReturn(0L);

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void shouldRejectNegativeUserId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer access-token");

        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.isAccessToken("access-token")).thenReturn(true);
        when(jwtService.extractUserId("access-token")).thenReturn(-101L);

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void shouldAuthenticateValidAccessToken() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer access-token");

        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        when(jwtService.isAccessToken("access-token")).thenReturn(true);
        when(jwtService.extractUserId("access-token")).thenReturn(101L);
        when(jwtService.extractPublicUserId("access-token")).thenReturn(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"));

        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        assertNotNull(authentication);
        assertInstanceOf(AuthenticatedUser.class, authentication.getPrincipal());
        AuthenticatedUser principal = (AuthenticatedUser) authentication.getPrincipal();
        assertEquals(101L, principal.userId());
        assertEquals(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"), principal.publicUserId());
        assertTrue(authentication.isAuthenticated());

        verify(jwtService).isAccessToken("access-token");
        verify(jwtService).extractUserId("access-token");
    }
}
