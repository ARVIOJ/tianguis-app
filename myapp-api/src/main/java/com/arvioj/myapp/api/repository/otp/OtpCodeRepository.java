package com.arvioj.myapp.api.repository.otp;

import com.arvioj.myapp.domain.entity.otp.OtpCode;
import com.arvioj.myapp.domain.repository.SoftDeleteRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface OtpCodeRepository extends SoftDeleteRepository<OtpCode, Integer> {

    @Query("""
        SELECT o FROM OtpCode o
        WHERE o.email = :email AND o.code = :code AND o.used = false
        ORDER BY o.id DESC
    """)
    Optional<OtpCode> findValidCode(@Param("email") String email, @Param("code") String code);
}
