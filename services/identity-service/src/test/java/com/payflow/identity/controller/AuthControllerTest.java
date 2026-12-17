package com.payflow.identity.controller;

import com.payflow.identity.dto.TokenPair;
import com.payflow.identity.entity.User;
import com.payflow.identity.exception.InvalidCredentialsException;
import com.payflow.identity.security.JwtService;
import com.payflow.identity.security.SecurityConfig;
import com.payflow.identity.service.RefreshTokenService;
import com.payflow.identity.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
class AuthControllerTest {

    private static final UUID PUBLIC_USER_ID =
            UUID.fromString("d9a8b75e-4b16-4f5c-a2d7-3b92b7b9e101");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private RefreshTokenService refreshTokenService;

    @Test
    void shouldRegisterUserSuccessfully() throws Exception {

        User user = new User(
                "Azfar",
                "azfar@example.com",
                "encodedPassword"
        );

        user.setId(1L);
        ReflectionTestUtils.setField(user, "publicId", PUBLIC_USER_ID);

        when(userService.registerUser(
                "Azfar",
                "azfar@example.com",
                "password123"
        )).thenReturn(user);

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "fullName": "Azfar",
                                    "email": "azfar@example.com",
                                    "password": "password123"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(PUBLIC_USER_ID.toString()))
                .andExpect(jsonPath("$.fullName").value("Azfar"))
                .andExpect(jsonPath("$.email").value("azfar@example.com"));

        verify(userService).registerUser(
                "Azfar",
                "azfar@example.com",
                "password123"
        );
    }


    @Test
    void shouldLoginUserSuccessfully() throws Exception {

        User user = new User(
                "Azfar",
                "azfar@example.com",
                "encodedPassword"
        );

        user.setId(1L);
        ReflectionTestUtils.setField(user, "publicId", PUBLIC_USER_ID);

        when(userService.authenticateUser(
                "azfar@example.com",
                "password123"
        )).thenReturn(user);

        when(jwtService.geneerateToken(
                1L,
                PUBLIC_USER_ID,
                "azfar@example.com"
        )).thenReturn("mock-access-token");

        com.payflow.identity.entity.RefreshToken refreshToken =
                mock(com.payflow.identity.entity.RefreshToken.class);

        when(refreshToken.getToken())
                .thenReturn("mock-refresh-token");

        when(refreshTokenService.createRefreshToken(user))
                .thenReturn(refreshToken);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "email": "azfar@example.com",
                                "password": "password123"
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(PUBLIC_USER_ID.toString()))
                .andExpect(jsonPath("$.fullName").value("Azfar"))
                .andExpect(jsonPath("$.email").value("azfar@example.com"))
                .andExpect(jsonPath("$.accessToken").value("mock-access-token"))
                .andExpect(jsonPath("$.refreshToken").value("mock-refresh-token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"));

        verify(userService).authenticateUser(
                "azfar@example.com",
                "password123"
        );

        verify(jwtService).geneerateToken(
                1L,
                PUBLIC_USER_ID,
                "azfar@example.com"
        );

        verify(refreshTokenService).createRefreshToken(user);
    }

    @Test
    void shouldReturnUnauthorizedWhenCredentialsAreInvalid()
            throws Exception {

        when(userService.authenticateUser(
                "azfar@example.com",
                "wrong-password"
        )).thenThrow(
                new InvalidCredentialsException(
                        "Invalid email or password"
                )
        );

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "email": "azfar@example.com",
                                    "password": "wrong-password"
                                }
                                """))
                .andExpect(status().isUnauthorized());

        verify(userService).authenticateUser(
                "azfar@example.com",
                "wrong-password"
        );

        verifyNoInteractions(jwtService);
        verifyNoInteractions(refreshTokenService);
    }

    @Test
    void shouldRefreshAccessAndRefreshTokensSuccessfully()
            throws Exception {

        TokenPair tokenPair = new TokenPair(
                "new-access-token",
                "new-refresh-token"
        );

        when(jwtService.isRefreshToken("valid-refresh-token"))
                .thenReturn(true);

        when(refreshTokenService.rotateRefreshToken("valid-refresh-token"))
                .thenReturn(tokenPair);

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "refreshToken": "valid-refresh-token"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("new-access-token"))
                .andExpect(jsonPath("$.refreshToken").value("new-refresh-token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"));

        verify(jwtService).isRefreshToken("valid-refresh-token");

        verify(refreshTokenService)
                .rotateRefreshToken("valid-refresh-token");

        verifyNoMoreInteractions(refreshTokenService);
    }

    @Test
    void shouldRejectAccessTokenAsRefreshToken() throws Exception {

        when(jwtService.isRefreshToken("valid-access-token"))
                .thenReturn(false);

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "refreshToken": "valid-access-token"
                                }
                                """))
                .andExpect(status().isUnauthorized());

        verify(jwtService).isRefreshToken("valid-access-token");

        verifyNoInteractions(refreshTokenService);
    }

    @Test
    void shouldLogoutSuccessfully() throws Exception {

        when(jwtService.isRefreshToken("valid-refresh-token"))
                .thenReturn(true);

        mockMvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "refreshToken": "valid-refresh-token"
                                }
                                """))
                .andExpect(status().isNoContent());

        verify(jwtService).isRefreshToken("valid-refresh-token");

        verify(refreshTokenService)
                .revokeRefreshToken("valid-refresh-token");
    }

    @Test
    void shouldRejectInvalidTokenDuringLogout() throws Exception {

        when(jwtService.isRefreshToken("invalid-access-token"))
                .thenReturn(false);

        mockMvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "refreshToken": "invalid-access-token"
                                }
                                """))
                .andExpect(status().isUnauthorized());

        verify(jwtService).isRefreshToken("invalid-access-token");

        verifyNoInteractions(refreshTokenService);
    }

    @Test
    void shouldRejectGetRequestsToPublicAuthEndpoints() throws Exception {

        mockMvc.perform(get("/api/v1/auth/register"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/auth/login"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/auth/refresh"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/auth/logout"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(userService, jwtService, refreshTokenService);
    }
}