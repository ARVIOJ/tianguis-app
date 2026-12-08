package com.arvioj.myapp.api.controller.core.dto;

import com.arvioj.myapp.domain.entity.core.OrgRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record InviteMemberRequest(
        @NotBlank @Email String email,
        @NotNull OrgRole role
) {}
