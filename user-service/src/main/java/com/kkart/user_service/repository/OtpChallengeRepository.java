package com.kkart.user_service.repository;

import com.kkart.user_service.entity.OtpChallenge;
import com.kkart.user_service.entity.OtpPurpose;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OtpChallengeRepository extends JpaRepository<OtpChallenge, Long> {
	Optional<OtpChallenge> findFirstByPhoneAndPurposeAndConsumedAtIsNullOrderByCreatedAtDescIdDesc(
			String phone, OtpPurpose purpose);

	Optional<OtpChallenge> findFirstByPhoneAndPurposeAndUserIdAndConsumedAtIsNullOrderByCreatedAtDescIdDesc(
			String phone, OtpPurpose purpose, Long userId);

	List<OtpChallenge> findByPhoneAndPurposeAndConsumedAtIsNull(String phone, OtpPurpose purpose);

	Optional<OtpChallenge> findFirstByPhoneAndPurposeOrderByCreatedAtDescIdDesc(String phone, OtpPurpose purpose);

	long countByPhoneAndPurposeAndCreatedAtAfter(String phone, OtpPurpose purpose, Instant since);
}
