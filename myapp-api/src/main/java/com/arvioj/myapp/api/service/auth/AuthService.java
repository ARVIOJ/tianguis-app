package com.arvioj.myapp.api.service.auth;

import com.arvioj.myapp.api.repository.iam.UserRepository;
import com.arvioj.myapp.api.repository.iam.UserSessionRepository;
import com.arvioj.myapp.api.security.JwtService;
import com.arvioj.myapp.api.service.core.OrganizationService;
import com.arvioj.myapp.domain.entity.iam.User;
import com.arvioj.myapp.domain.entity.iam.UserSession;
import com.arvioj.myapp.domain.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    @Value("${app.jwt.refresh-expiration-days}")
    private long refreshExpirationDays;

    private final OtpService otpService;
    private final UserRepository userRepository;
    private final UserSessionRepository userSessionRepository;
    private final JwtService jwtService;
    private final OrganizationService organizationService;

    public void requestOtp(String email) {
        otpService.requestOtp(email.toLowerCase().trim());
    }

    /**
     * Valida el OTP, crea el usuario si es la primera vez que entra
     * (equivalente a un signup implicito), le crea su closet personal si
     * es nuevo, y devuelve access + refresh token.
     */
    @Transactional
    public Map<String, Object> validateOtpAndLogin(String email, String code, String userAgent, String ipAddress) {
        final String normalizedEmail = email.toLowerCase().trim();
        otpService.validateOtp(normalizedEmail, code);

        Optional<User> existing = userRepository.findByEmailAndTsDeletedIsNull(normalizedEmail);
        boolean isNewUser = existing.isEmpty();

        User user = existing.orElseGet(() -> userRepository.save(User.builder()
                .email(normalizedEmail)
                .active(true)
                .build()));

        if (isNewUser) {
            organizationService.createPersonalOrganization(user);
        }

        return issueTokens(user, userAgent, ipAddress);
    }

    @Transactional
    public Map<String, Object> refresh(String refreshToken, String userAgent, String ipAddress) {
        UserSession session = userSessionRepository.findByRefreshTokenAndRevokedFalse(hash(refreshToken))
                .orElseThrow(() -> new UnauthorizedException("Sesion invalida"));

        if (session.getExpiresAt().before(Timestamp.from(Instant.now()))) {
            throw new UnauthorizedException("La sesion expiro, inicia sesion de nuevo");
        }

        User user = userRepository.findById(session.getUserId())
                .orElseThrow(() -> new UnauthorizedException("Usuario no encontrado"));

        session.setRevoked(true);
        userSessionRepository.save(session);

        return issueTokens(user, userAgent, ipAddress);
    }

    private Map<String, Object> issueTokens(User user, String userAgent, String ipAddress) {
        String accessToken = jwtService.generateAccessToken(user.getEmail());
        String refreshToken = UUID.randomUUID().toString();

        UserSession session = UserSession.builder()
                .userId(user.getId())
                // Se guarda el hash, nunca el token real -- si alguien lee
                // la tabla directo de la base de datos, esto no le sirve
                // para autenticarse (igual que nunca se guarda una
                // contrasena en texto plano).
                .refreshToken(hash(refreshToken))
                .userAgent(userAgent)
                .ipAddress(ipAddress)
                .expiresAt(Timestamp.from(Instant.now().plus(refreshExpirationDays, ChronoUnit.DAYS)))
                .revoked(false)
                .build();
        userSessionRepository.save(session);

        return Map.of(
                "accessToken", accessToken,
                "refreshToken", refreshToken,
                "email", user.getEmail()
        );
    }

    private static String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes()));
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo calcular el hash del token", e);
        }
    }
}
