package com.arvioj.myapp.api.controller.core;

import com.arvioj.myapp.api.controller.core.dto.InviteMemberRequest;
import com.arvioj.myapp.api.service.core.OrganizationService;
import com.arvioj.myapp.domain.dto.ApiResponse;
import com.arvioj.myapp.domain.entity.iam.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * "Quien puede ver/editar" un closet: una Organization con miembros, y
 * cada miembro con un rol.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/organizations")
@Tag(name = "Organizations", description = "Closets compartidos y quien tiene acceso")
public class OrganizationController {

    private final OrganizationService organizationService;

    @GetMapping
    @Operation(summary = "Lista los closets a los que el usuario tiene acceso, con su rol en cada uno")
    public ApiResponse<List<OrganizationService.MyOrganization>> getMine(@AuthenticationPrincipal User currentUser) {
        return ApiResponse.ok(organizationService.findMine(currentUser.getEmail()));
    }

    @GetMapping("/{id}/members")
    @Operation(summary = "Lista quien tiene acceso a un closet")
    public ApiResponse<List<OrganizationService.MemberDTO>> getMembers(@PathVariable Integer id,
                                                                        @AuthenticationPrincipal User currentUser) {
        return ApiResponse.ok(organizationService.listMembers(id, currentUser.getEmail()));
    }

    @PostMapping("/{id}/members")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Invita a alguien por correo (solo el dueno del closet puede hacerlo)")
    public ApiResponse<OrganizationService.MemberDTO> invite(@PathVariable Integer id,
                                                              @Valid @RequestBody InviteMemberRequest body,
                                                              @AuthenticationPrincipal User currentUser) {
        return ApiResponse.ok(organizationService.invite(id, currentUser.getEmail(), body.email(), body.role()));
    }

    @DeleteMapping("/{id}/members/{memberId}")
    @Operation(summary = "Quita el acceso de alguien a un closet (solo el dueno)")
    public ApiResponse<Void> removeMember(@PathVariable Integer id, @PathVariable Integer memberId,
                                           @AuthenticationPrincipal User currentUser) {
        organizationService.removeMember(id, currentUser.getEmail(), memberId);
        return ApiResponse.ok(null);
    }
}
