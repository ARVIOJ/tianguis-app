package com.arvioj.myapp.api.service.core;

import com.arvioj.myapp.api.repository.core.OrganizationMemberRepository;
import com.arvioj.myapp.api.repository.core.OrganizationRepository;
import com.arvioj.myapp.domain.entity.core.Organization;
import com.arvioj.myapp.domain.entity.core.OrganizationMember;
import com.arvioj.myapp.domain.entity.core.OrgRole;
import com.arvioj.myapp.domain.entity.iam.User;
import com.arvioj.myapp.domain.exception.BadRequestException;
import com.arvioj.myapp.domain.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * "Quien puede ver/editar" un closet. En vez de permisos granulares por
 * accion, cada closet (Organization) tiene miembros con uno de tres roles
 * fijos (OWNER, EDITOR, VIEWER): alcanza de sobra para compartir un closet
 * y se entiende de un vistazo.
 */
@Service
@RequiredArgsConstructor
public class OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final OrganizationMemberRepository memberRepository;
    private final OrganizationAccessService accessService;

    public record MyOrganization(Integer id, String name, OrgRole role) {}

    public List<MyOrganization> findMine(String email) {
        return memberRepository.findByEmailIgnoreCase(email).stream()
                .map(m -> organizationRepository.findById(m.getOrganizationId())
                        .map(org -> new MyOrganization(org.getId(), org.getName(), m.getRole()))
                        .orElse(null))
                .filter(Objects::nonNull)
                .toList();
    }

    /** Se llama una sola vez, la primera vez que alguien entra a la app. */
    @Transactional
    public Organization createPersonalOrganization(User user) {
        Organization organization = organizationRepository.save(Organization.builder().name("Mi clóset").build());
        memberRepository.save(OrganizationMember.builder()
                .organizationId(organization.getId())
                .email(user.getEmail())
                .role(OrgRole.OWNER)
                .build());
        return organization;
    }

    public record MemberDTO(Integer id, String email, OrgRole role) {}

    public List<MemberDTO> listMembers(Integer organizationId, String requesterEmail) {
        accessService.requireMember(organizationId, requesterEmail);
        return memberRepository.findByOrganizationId(organizationId).stream()
                .map(m -> new MemberDTO(m.getId(), m.getEmail(), m.getRole()))
                .toList();
    }

    @Transactional
    public MemberDTO invite(Integer organizationId, String requesterEmail, String inviteeEmail, OrgRole role) {
        accessService.requireOwner(organizationId, requesterEmail);
        String normalized = inviteeEmail.toLowerCase().trim();

        if (memberRepository.findByOrganizationIdAndEmailIgnoreCase(organizationId, normalized).isPresent()) {
            throw new BadRequestException("Esa persona ya tiene acceso a este closet");
        }
        OrganizationMember member = memberRepository.save(OrganizationMember.builder()
                .organizationId(organizationId)
                .email(normalized)
                .role(role)
                .build());
        return new MemberDTO(member.getId(), member.getEmail(), member.getRole());
    }

    @Transactional
    public void removeMember(Integer organizationId, String requesterEmail, Integer memberId) {
        accessService.requireOwner(organizationId, requesterEmail);
        OrganizationMember member = memberRepository.findById(memberId)
                .filter(m -> m.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Miembro no encontrado"));
        if (member.getEmail().equalsIgnoreCase(requesterEmail)) {
            throw new BadRequestException("No puedes quitarte a ti mismo -- primero transfiere la propiedad");
        }
        memberRepository.delete(member);
    }
}
