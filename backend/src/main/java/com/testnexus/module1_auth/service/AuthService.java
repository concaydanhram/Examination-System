package com.testnexus.module1_auth.service;

import com.testnexus.module1_auth.dto.AuthDto;
import com.testnexus.module1_auth.entity.RefreshToken;
import com.testnexus.module1_auth.entity.User;
import com.testnexus.module1_auth.entity.UserSession;
import com.testnexus.module1_auth.repository.RefreshTokenRepository;
import com.testnexus.module1_auth.repository.UserRepository;
import com.testnexus.module1_auth.repository.UserSessionRepository;
import com.testnexus.module1_auth.security.JwtUtil;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class AuthService {

    private static final int REFRESH_DAYS = 7;

    private final AuthenticationManager authManager;
    private final UserRepository userRepo;
    private final UserSessionRepository sessionRepo;
    private final RefreshTokenRepository refreshRepo;
    private final JwtUtil jwtUtil;
    private final AuditLogService audit;

    public AuthService(AuthenticationManager authManager, UserRepository userRepo,
                       UserSessionRepository sessionRepo, RefreshTokenRepository refreshRepo,
                       JwtUtil jwtUtil, AuditLogService audit) {
        this.authManager = authManager; this.userRepo = userRepo; this.sessionRepo = sessionRepo;
        this.refreshRepo = refreshRepo; this.jwtUtil = jwtUtil; this.audit = audit;
    }

    /** Single Active Session: a new login replaces the previous session and refresh token. */
    @Transactional
    public AuthDto.AuthResponse login(AuthDto.LoginRequest req, String device, String ip) {
        String email = req.getEmail().trim().toLowerCase();
        try {
            authManager.authenticate(new UsernamePasswordAuthenticationToken(email, req.getPassword()));
        } catch (AccountStatusException e) {
            throw e; // deactivated account -> 403 via GlobalExceptionHandler
        } catch (AuthenticationException e) {
            throw new BadCredentialsException("Invalid email or password.");
        }
        User user = userRepo.findByEmail(email)
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password."));

        sessionRepo.deleteByUserId(user.getId());
        refreshRepo.deleteByUserId(user.getId());
        sessionRepo.flush();

        String sessionId = jwtUtil.generateOpaqueId();
        sessionRepo.save(new UserSession(user.getId(), sessionId, trunc(device), ip));
        String refresh = jwtUtil.generateOpaqueId();
        refreshRepo.save(new RefreshToken(user.getId(), refresh, LocalDateTime.now().plusDays(REFRESH_DAYS)));

        audit.log(user, "LOGIN", "User", user.getId(), null, null, ip);
        return toResponse(user, jwtUtil.generateToken(user, sessionId), refresh);
    }

    /** Exchanges a valid refresh token for a new access token on the user's current session. */
    @Transactional
    public AuthDto.RefreshResponse refresh(String refreshToken) {
        RefreshToken rt = refreshRepo.findByToken(refreshToken)
                .filter(RefreshToken::isValid)
                .orElseThrow(() -> new BadCredentialsException("Refresh token is invalid or expired."));
        User user = userRepo.findById(rt.getUserId())
                .filter(User::isEnabled)
                .orElseThrow(() -> new BadCredentialsException("Account is not available."));
        UserSession session = sessionRepo.findByUserId(user.getId())
                .orElseThrow(() -> new BadCredentialsException("Session ended. Please sign in again."));
        session.setLastActivity(LocalDateTime.now());
        sessionRepo.save(session);
        return new AuthDto.RefreshResponse(jwtUtil.generateToken(user, session.getSessionId()));
    }

    @Transactional
    public void logout(User user, String ip) {
        sessionRepo.deleteByUserId(user.getId());
        refreshRepo.deleteByUserId(user.getId());
        audit.log(user, "LOGOUT", "User", user.getId(), null, null, ip);
    }

    public static AuthDto.AuthResponse toResponse(User u, String token, String refresh) {
        return new AuthDto.AuthResponse(token, refresh, u.getId(), u.getName(), u.getEmail(), u.getRole().name(),
                u.getBranch(), u.getYear(), u.getRoll(), u.getDept(), u.getSubject(), u.getInstitute(),
                u.getPhone(), u.isMustChangePassword(), u.isCanEditProfile());
    }

    private static String trunc(String s) { return s == null ? null : s.length() > 250 ? s.substring(0, 250) : s; }
}
