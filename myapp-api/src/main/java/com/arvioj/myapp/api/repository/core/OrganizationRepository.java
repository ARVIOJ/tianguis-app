package com.arvioj.myapp.api.repository.core;

import com.arvioj.myapp.domain.entity.core.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface OrganizationRepository extends JpaRepository<Organization, Integer> {
}
