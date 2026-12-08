package com.arvioj.myapp.api.controller.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record ValidateOtpRequest(@NotBlank @Email String email, @NotBlank String code) {
}
