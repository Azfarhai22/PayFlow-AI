package com.payflow.identity.controller;

import com.payflow.identity.dto.*;
import com.payflow.identity.entity.RefreshToken;
import com.payflow.identity.entity.User;
import com.payflow.identity.security.JwtService;
import com.payflow.identity.service.RefreshTokenService;
import com.payflow.identity.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController 
@RequestMapping ("/api/v1/auth")
public class AuthController {
    private final UserService userService;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    public AuthController(UserService userService, JwtService jwtService, RefreshTokenService refreshTokenService) {
        this.userService = userService;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
    }

    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> register(@Valid @RequestBody  RegisterRequest request) {
        User user = userService.registerUser(
            request.getFullName(),
            request.getEmail(), 
            request.getPassword()
        );

        RegisterResponse response = new RegisterResponse(
            user.getId(),
            user.getFullName(),
            user.getEmail(),
            user.getCreatedAt()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);

    }
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
        @Valid @RequestBody LoginRequest request) {

            User user = userService.authenticateUser(
                request.getEmail(),
                request.getPassword()
            );

            String accessToken= jwtService.geneerateToken(
                    user.getId(),
                    user.getEmail()
            );

            String refreshToken = refreshTokenService
                    .createRefreshToken(user)
                    .getToken();

            LoginResponse response = new LoginResponse(
                    user.getId(),
                    user.getFullName(),
                    user.getEmail(),
                    accessToken,
                    refreshToken,
                    "Bearer"
            );



            return ResponseEntity.ok(response);
        }
        @PostMapping("/refresh")
        public ResponseEntity<RefreshTokenResponse> refreshAccessToken(
            @Valid @RequestBody RefreshTokenRequest request) {

        String token = request.getRefreshToken();

        if(!jwtService.isRefreshToken(token)){
            throw new ResponseStatusException
                    (HttpStatus.UNAUTHORIZED,
                            "Invalid refresh token"
                    );
        }

            RefreshToken refreshToken =
                    refreshTokenService.validateRefreshToken(token);

        User user = refreshToken.getUser();

        String newAccessToken = jwtService.geneerateToken(
                user.getId(),
                user.getEmail()
        );

        RefreshTokenResponse response = new RefreshTokenResponse(
                newAccessToken,
                "Bearer"
        );
        return ResponseEntity.ok(response);
        }
        @PostMapping("/logout")
        public ResponseEntity<Void> logout(
                @Valid @RequestBody RefreshTokenRequest request){
       String token = request.getRefreshToken();

       if(!jwtService.isRefreshToken(token)){
           throw new ResponseStatusException(
                   HttpStatus.UNAUTHORIZED,
                   "Invalid refresh token"
           );
       }
       refreshTokenService.revokeRefreshToken(token);

       return ResponseEntity.noContent().build();

        }

        @GetMapping ("/profile")
        public ResponseEntity<String> getProfile() {
            // Implementation for fetching user profile
            return ResponseEntity.ok("JWT authentication successful! ");
        }
}
