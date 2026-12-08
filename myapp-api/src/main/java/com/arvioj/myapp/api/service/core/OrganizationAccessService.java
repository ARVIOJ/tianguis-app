package com.arvioj.myapp.api.service.core;

import com.arvioj.myapp.api.repository.core.OrganizationMemberRepository;
import com.arvioj.myapp.domain.entity.core.OrganizationMember;
import com.arvioj.myapp.domain.entity.core.OrgRole;
import com.arvioj.myapp.domain.exception.ForbiddenException;
import com.arvioj.myapp.domain.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Valida el header X-Closet-Id contra la membresia del usuario en cada
 * request. El token dice quien eres; el header, desde que closet estas
 * mirando. Las dos cosas se comprueban juntas antes de dejar pasar nada.
 */
@Service
@RequiredArgsConstructor
public class OrganizationAccessService {

    private final OrganizationMemberRepository memberRepository;

    /** Cualquier miembro (OWNER, EDITOR o VIEWER) puede leer. */
    public OrganizationMember requireMember(Integer organizationId, String email) {
        return memberRepository.findByOrganizationIdAndEmailIgnoreCase(organizationId, email)
                .orElseThrow(() -> new ResourceNotFoundException("Closet " + organizationId + " no encontrado"));
    }

    /** OWNER o EDITOR pueden crear/editar/borrar -- VIEWER es solo lectura. */
    public OrganizationMember requireEditor(Integer organizationId, String email) {
        OrganizationMember member = requireMember(organizationId, email);
        if (member.getRole() == OrgRole.VIEWER) {
            throw new ForbiddenException("Tienes acceso de solo lectura a este closet");
        }
        return member;
    }

    /** Solo el dueno puede invitar o quitar gente. */
    public OrganizationMember requireOwner(Integer organizationId, String email) {
        OrganizationMember member = requireMember(organizationId, email);
        if (member.getRole() != OrgRole.OWNER) {
            throw new ForbiddenException("Solo el dueno del closet puede hacer esto");
        }
        return member;
    }
}
