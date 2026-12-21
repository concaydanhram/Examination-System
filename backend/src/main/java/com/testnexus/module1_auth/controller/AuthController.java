package com.testnexus.module1_auth.controller;

import com.testnexus.module1_auth.dto.AuthDto;
import com.testnexus.module1_auth.entity.User;
import com.testnexus.module1_auth.service.AuthService;
import com.testnexus.module1_auth.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) { this.authService = authService; }

    @PostMapping("/login")
    public AuthDto.AuthResponse login(@Valid @RequestBody AuthDto.LoginRequest req, HttpServletRequest http) {
        return authService.login(req, http.getHeader("User-Agent"), http.getRemoteAddr());
    }

    /** Self-registration is intentionally disabled: accounts are provisioned by the Head Admin. */
    @PostMapping("/register")
    public ResponseEntity<Map<String, String>> register() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("error", "Self-registration is disabled. Ask your Head Admin to create an account."));
    }

    /** Valid token + still-active session reaching this point means the caller is authenticated. */
    @GetMapping("/validate")
    public Map<String, Object> validate(@AuthenticationPrincipal User user) {
        return Map.of("valid", true, "user", UserService.toProfile(user));
    }

    @PostMapping("/refresh-token")
    public AuthDto.RefreshResponse refresh(@Valid @RequestBody AuthDto.RefreshRequest req) {
        return authService.refresh(req.getRefreshToken());
    }

    @PostMapping("/logout")
    public Map<String, String> logout(@AuthenticationPrincipal User user, HttpServletRequest http) {
        authService.logout(user, http.getRemoteAddr());
        return Map.of("message", "Logged out.");
    }

    /** Single active session per account, so this is equivalent to /logout. */
    @PostMapping("/logout-all")
    public Map<String, String> logoutAll(@AuthenticationPrincipal User user, HttpServletRequest http) {
        authService.logout(user, http.getRemoteAddr());
        return Map.of("message", "Logged out of all sessions.");
    }
}
