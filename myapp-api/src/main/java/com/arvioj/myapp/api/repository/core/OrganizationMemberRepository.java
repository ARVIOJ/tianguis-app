package com.arvioj.myapp.api.repository.core;

import com.arvioj.myapp.domain.entity.core.OrganizationMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrganizationMemberRepository extends JpaRepository<OrganizationMember, Integer> {

    List<OrganizationMember> findByEmailIgnoreCase(String email);

    List<OrganizationMember> findByOrganizationId(Integer organizationId);

    Optional<OrganizationMember> findByOrganizationIdAndEmailIgnoreCase(Integer organizationId, String email);
}
