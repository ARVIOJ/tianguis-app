package com.arvioj.myapp.api.controller.auth;

import com.arvioj.myapp.api.controller.auth.dto.RefreshTokenRequest;
import com.arvioj.myapp.api.controller.auth.dto.RequestOtpRequest;
import com.arvioj.myapp.api.controller.auth.dto.ValidateOtpRequest;
import com.arvioj.myapp.api.service.auth.AuthService;
import com.arvioj.myapp.domain.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/auth")
@Tag(name = "Auth", description = "Login por OTP y manejo de sesiones")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/otp")
    @Operation(summary = "Genera y envia un OTP al correo indicado")
    public ApiResponse<Void> requestOtp(@Valid @RequestBody RequestOtpRequest body) {
        authService.requestOtp(body.email());
        return ApiResponse.ok(null);
    }

    @PostMapping("/otp/validate")
    @Operation(summary = "Valida el OTP y entrega accessToken + refreshToken")
    public ApiResponse<Object> validateOtp(@Valid @RequestBody ValidateOtpRequest body, HttpServletRequest request) {
        var tokens = authService.validateOtpAndLogin(
                body.email(), body.code(), request.getHeader("User-Agent"), request.getRemoteAddr());
        return ApiResponse.ok(tokens);
    }

    @PostMapping("/sessions/refresh")
    @Operation(summary = "Renueva el accessToken usando el refreshToken")
    public ApiResponse<Object> refresh(@Valid @RequestBody RefreshTokenRequest body, HttpServletRequest request) {
        var tokens = authService.refresh(body.refreshToken(), request.getHeader("User-Agent"), request.getRemoteAddr());
        return ApiResponse.ok(tokens);
    }
}
