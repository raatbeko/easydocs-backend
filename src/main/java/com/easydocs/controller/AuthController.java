package com.easydocs.controller;

import com.easydocs.model.dto.AuthRequest;
import com.easydocs.model.dto.AuthResponse;
import com.easydocs.model.dto.RegisterRequest;
import com.easydocs.model.entity.UserEntity;
import com.easydocs.service.JwtService;
import com.easydocs.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final UserService userService;
    private final JwtService jwtService;

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody AuthRequest request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));
        } catch (Exception e) {
            return ResponseEntity.status(401).body(Map.of("message", "Неверный логин или пароль"));
        }

        UserEntity user = userService.findByUsername(request.getUsername());

        if (!user.isEmailVerified()) {
            return ResponseEntity.status(403).body(Map.of(
                    "message", "EMAIL_NOT_VERIFIED",
                    "email", user.getEmail() != null ? user.getEmail() : ""
            ));
        }

        String token = jwtService.generateToken(user);
        return ResponseEntity.ok(AuthResponse.builder()
                .token(token)
                .username(user.getUsername())
                .role(user.getRole().name())
                .build());
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody RegisterRequest request) {
        try {
            UserEntity user = userService.register(
                    request.getUsername(), request.getEmail(), request.getPassword());
            return ResponseEntity.ok(AuthResponse.builder()
                    .requiresVerification(true)
                    .email(user.getEmail())
                    .username(user.getUsername())
                    .build());
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/verify-email")
    public ResponseEntity<?> verifyEmail(@RequestBody Map<String, String> body) {
        try {
            UserEntity user = userService.verifyEmail(body.get("email"), body.get("code"));
            String token = jwtService.generateToken(user);
            return ResponseEntity.ok(AuthResponse.builder()
                    .token(token)
                    .username(user.getUsername())
                    .role(user.getRole().name())
                    .build());
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/resend-code")
    public ResponseEntity<?> resendCode(@RequestBody Map<String, String> body) {
        try {
            userService.resendVerificationCode(body.get("email"));
            return ResponseEntity.ok(Map.of("message", "Код отправлен"));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@RequestBody Map<String, String> body) {
        try {
            userService.forgotPassword(body.get("email"));
            return ResponseEntity.ok(Map.of("message", "Код отправлен на email"));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@RequestBody Map<String, String> body) {
        try {
            userService.resetPassword(body.get("email"), body.get("code"), body.get("newPassword"));
            return ResponseEntity.ok(Map.of("message", "Пароль успешно изменён"));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/me")
    public ResponseEntity<AuthResponse> me(
            org.springframework.security.core.Authentication authentication) {
        UserEntity user = userService.findByUsername(authentication.getName());
        return ResponseEntity.ok(AuthResponse.builder()
                .token("")
                .username(user.getUsername())
                .role(user.getRole().name())
                .build());
    }
}
