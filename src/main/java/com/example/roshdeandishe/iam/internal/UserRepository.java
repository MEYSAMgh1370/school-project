package com.example.roshdeandishe.iam.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface UserRepository extends JpaRepository<UserEntity, Long> {

    boolean existsByIdAndStatus(Long id, UserEntity.UserStatus status);

    Optional<UserEntity> findByEmail(String email);

    Optional<UserEntity> findByPhoneNumber(String phoneNumber);

    @Query("select u.id as id, u.fullName as fullName from UserEntity u where u.id in :ids")
    List<NameRow> findNamesById(Collection<Long> ids);

    /**
     * ایمیل‌ها در ثبت‌نام نرمال (lower-case) نمی‌شوند و یکتایی case-sensitive است، پس چند ردیف
     * ممکن است فقط در حروف بزرگ/کوچک فرق کنند - فقط برای PlatformAdminProvisioner که ابهام را رد می‌کند.
     */
    List<UserEntity> findAllByEmailIgnoreCase(String email);

    interface NameRow {
        Long getId();
        String getFullName();
    }
}
