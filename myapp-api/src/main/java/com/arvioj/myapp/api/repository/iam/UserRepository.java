package com.arvioj.myapp.api.repository.iam;

import com.arvioj.myapp.domain.entity.iam.User;
import com.arvioj.myapp.domain.repository.SoftDeleteRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends SoftDeleteRepository<User, Integer> {
    Optional<User> findByEmailAndTsDeletedIsNull(String email);
}
