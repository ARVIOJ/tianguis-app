package com.arvioj.myapp.api.repository.iam;

import com.arvioj.myapp.domain.entity.iam.UserSession;
import com.arvioj.myapp.domain.repository.SoftDeleteRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserSessionRepository extends SoftDeleteRepository<UserSession, Integer> {
    Optional<UserSession> findByRefreshTokenAndRevokedFalse(String refreshToken);
}
