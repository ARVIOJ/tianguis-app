package com.arvioj.myapp.api.service.auth;

import com.arvioj.myapp.api.repository.otp.OtpCodeRepository;
import com.arvioj.myapp.domain.entity.otp.OtpCode;
import com.arvioj.myapp.domain.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class OtpService {

    private static final int EXPIRATION_MINUTES = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final OtpCodeRepository otpCodeRepository;
    private final MailService mailService;

    public void requestOtp(String email) {
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));

        OtpCode otp = OtpCode.builder()
                .email(email)
                .code(code)
                .expiresAt(Timestamp.from(Instant.now().plus(EXPIRATION_MINUTES, ChronoUnit.MINUTES)))
                .used(false)
                .build();
        otpCodeRepository.save(otp);

        mailService.sendOtpEmail(email, code);
    }

    public void validateOtp(String email, String code) {
        OtpCode otp = otpCodeRepository.findValidCode(email, code)
                .orElseThrow(() -> new BadRequestException("Codigo invalido"));

        if (otp.getExpiresAt().before(Timestamp.from(Instant.now()))) {
            throw new BadRequestException("El codigo ha expirado, solicita uno nuevo");
        }

        otp.setUsed(true);
        otpCodeRepository.save(otp);
    }
}
