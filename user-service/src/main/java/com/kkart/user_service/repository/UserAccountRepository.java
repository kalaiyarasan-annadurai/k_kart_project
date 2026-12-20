package com.kkart.user_service.repository;

import com.kkart.user_service.entity.UserAccount;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
	Optional<UserAccount> findByEmailIgnoreCase(String email);

	boolean existsByEmailIgnoreCase(String email);

	Optional<UserAccount> findByPhoneAndPhoneVerifiedTrue(String phone);

	boolean existsByPhoneAndPhoneVerifiedTrueAndIdNot(String phone, Long id);

	List<UserAccount> findByPhoneAndPhoneVerifiedFalse(String phone);
}
