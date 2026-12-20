package com.kkart.user_service.service;

import com.kkart.user_service.dto.AccountResponse;
import com.kkart.user_service.dto.AuthResponse;
import com.kkart.user_service.dto.OtpRequestResponse;
import com.kkart.user_service.entity.OtpChallenge;
import com.kkart.user_service.entity.OtpPurpose;
import com.kkart.user_service.entity.UserAccount;
import com.kkart.user_service.repository.OtpChallengeRepository;
import com.kkart.user_service.repository.UserAccountRepository;
import com.kkart.user_service.util.PhoneNumberNormalizer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OtpService {
	private static final SecureRandom RANDOM = new SecureRandom();

	private final OtpChallengeRepository challenges;
	private final UserAccountRepository users;
	private final AccountService accountService;
	private final WhatsAppOtpSender otpSender;
	private final PasswordEncoder passwordEncoder;
	private final byte[] pepperBytes;
	private final String defaultCountryCode;
	private final int ttlSeconds;
	private final int resendCooldownSeconds;
	private final int maxPerHour;
	private final int maxAttempts;

	public OtpService(
			OtpChallengeRepository challenges,
			UserAccountRepository users,
			AccountService accountService,
			WhatsAppOtpSender otpSender,
			PasswordEncoder passwordEncoder,
			@Value("${app.otp.pepper:}") String otpPepper,
			@Value("${app.jwt.secret:}") String jwtSecret,
			@Value("${app.phone.default-country-code:+91}") String defaultCountryCode,
			@Value("${app.otp.ttl-seconds:300}") int ttlSeconds,
			@Value("${app.otp.resend-cooldown-seconds:60}") int resendCooldownSeconds,
			@Value("${app.otp.max-per-hour:5}") int maxPerHour,
			@Value("${app.otp.max-attempts:5}") int maxAttempts) {
		this.challenges = challenges;
		this.users = users;
		this.accountService = accountService;
		this.otpSender = otpSender;
		this.passwordEncoder = passwordEncoder;
		String secretMaterial = (otpPepper != null && !otpPepper.isBlank()) ? otpPepper : ("kkart-otp-pepper:" + jwtSecret);
		if (secretMaterial.getBytes(StandardCharsets.UTF_8).length < 16) {
			throw new IllegalStateException("OTP_HASH_PEPPER (or APP_JWT_SECRET fallback) must be configured");
		}
		this.pepperBytes = secretMaterial.getBytes(StandardCharsets.UTF_8);
		this.defaultCountryCode = defaultCountryCode;
		this.ttlSeconds = ttlSeconds;
		this.resendCooldownSeconds = resendCooldownSeconds;
		this.maxPerHour = maxPerHour;
		this.maxAttempts = maxAttempts;
	}

	@Transactional
	public OtpRequestResponse requestLoginOtp(String rawPhone) {
		String phone = PhoneNumberNormalizer.normalize(rawPhone, defaultCountryCode);
		return createAndSend(phone, OtpPurpose.LOGIN, null);
	}

	@Transactional
	public OtpRequestResponse requestRegisterOtp(String rawPhone, String rawEmail) {
		String phone = PhoneNumberNormalizer.normalize(rawPhone, defaultCountryCode);
		if (users.findByPhoneAndPhoneVerifiedTrue(phone).isPresent()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"This phone number is already registered. Please sign in.");
		}
		String email = normalizeOptionalEmail(rawEmail);
		if (email != null && users.existsByEmailIgnoreCase(email)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"An account with this email already exists. Please sign in.");
		}
		return createAndSend(phone, OtpPurpose.REGISTER, null);
	}

	@Transactional(noRollbackFor = ResponseStatusException.class)
	public AuthResponse verifyRegisterOtp(String rawPhone, String code, String fullName, String rawEmail,
			String rawPassword) {
		String phone = PhoneNumberNormalizer.normalize(rawPhone, defaultCountryCode);
		String trimmedName = fullName == null ? "" : fullName.trim();
		if (trimmedName.length() < 2 || trimmedName.length() > 100) {
			throw new IllegalArgumentException("Enter a name between 2 and 100 characters");
		}
		String email = normalizeOptionalEmail(rawEmail);
		String password = (rawPassword == null || rawPassword.isBlank()) ? null : rawPassword;
		if (password != null && (password.length() < 8 || password.length() > 72)) {
			throw new IllegalArgumentException("Password must be between 8 and 72 characters");
		}

		consumeValidChallenge(phone, OtpPurpose.REGISTER, null, code);

		if (users.findByPhoneAndPhoneVerifiedTrue(phone).isPresent()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"This phone number is already registered. Please sign in.");
		}
		if (email != null && users.existsByEmailIgnoreCase(email)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"An account with this email already exists. Please sign in.");
		}

		clearUnverifiedPhoneClaims(phone, null);
		UserAccount created = new UserAccount();
		created.setPhone(phone);
		created.setPhoneVerified(true);
		created.setFullName(trimmedName);
		created.setEmail(email);
		if (password != null) {
			created.setPasswordHash(passwordEncoder.encode(password));
		}
		created.setRole("CUSTOMER");
		return accountService.issueAuthResponse(users.save(created));
	}

	@Transactional(noRollbackFor = ResponseStatusException.class)
	public AuthResponse verifyLoginOtp(String rawPhone, String code) {
		String phone = PhoneNumberNormalizer.normalize(rawPhone, defaultCountryCode);
		consumeValidChallenge(phone, OtpPurpose.LOGIN, null, code);

		UserAccount user = users.findByPhoneAndPhoneVerifiedTrue(phone).orElseGet(() -> {
			clearUnverifiedPhoneClaims(phone, null);
			UserAccount created = new UserAccount();
			created.setPhone(phone);
			created.setPhoneVerified(true);
			created.setFullName(defaultShopperName(phone));
			created.setRole("CUSTOMER");
			return users.save(created);
		});
		return accountService.issueAuthResponse(user);
	}

	@Transactional
	public OtpRequestResponse requestPhoneVerifyOtp(Long userId, String rawPhone) {
		String phone = PhoneNumberNormalizer.normalize(rawPhone, defaultCountryCode);
		users.findById(userId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
		if (users.existsByPhoneAndPhoneVerifiedTrueAndIdNot(phone, userId)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This phone number is already verified on another account");
		}
		return createAndSend(phone, OtpPurpose.VERIFY_PHONE, userId);
	}

	@Transactional(noRollbackFor = ResponseStatusException.class)
	public AccountResponse verifyPhoneOtp(Long userId, String rawPhone, String code) {
		String phone = PhoneNumberNormalizer.normalize(rawPhone, defaultCountryCode);
		UserAccount user = users.findById(userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
		consumeValidChallenge(phone, OtpPurpose.VERIFY_PHONE, userId, code);

		if (users.existsByPhoneAndPhoneVerifiedTrueAndIdNot(phone, userId)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This phone number is already verified on another account");
		}
		clearUnverifiedPhoneClaims(phone, userId);
		user.setPhone(phone);
		user.setPhoneVerified(true);
		return accountService.toAccountResponse(users.save(user));
	}

	private OtpRequestResponse createAndSend(String phone, OtpPurpose purpose, Long userId) {
		Instant now = Instant.now();
		challenges.findFirstByPhoneAndPurposeOrderByCreatedAtDescIdDesc(phone, purpose).ifPresent(latest -> {
			long elapsed = Duration.between(latest.getCreatedAt(), now).getSeconds();
			if (elapsed < resendCooldownSeconds) {
				long wait = resendCooldownSeconds - Math.max(elapsed, 0);
				throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
						"Please wait " + wait + " seconds before requesting another OTP.");
			}
		});

		long sentLastHour = challenges.countByPhoneAndPurposeAndCreatedAtAfter(phone, purpose, now.minus(Duration.ofHours(1)));
		if (sentLastHour >= maxPerHour) {
			throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
					"Too many OTP requests for this number. Please try again later.");
		}

		List<OtpChallenge> previousActive = challenges.findByPhoneAndPurposeAndConsumedAtIsNull(phone, purpose);
		for (OtpChallenge old : previousActive) {
			if (userId == null || userId.equals(old.getUserId())) {
				old.setConsumedAt(now);
			}
		}

		String code = String.format("%06d", RANDOM.nextInt(1_000_000));
		OtpChallenge challenge = new OtpChallenge();
		challenge.setPhone(phone);
		challenge.setPurpose(purpose);
		challenge.setUserId(userId);
		challenge.setCodeHash(hashCode(phone, purpose, userId, code));
		challenge.setExpiresAt(now.plusSeconds(ttlSeconds));
		challenge.setMaxAttempts(maxAttempts);
		challenge.setCreatedAt(now);
		challenges.save(challenge);

		otpSender.sendOtp(phone, code, purpose, ttlSeconds);
		return new OtpRequestResponse("OTP sent to your WhatsApp number", resendCooldownSeconds, ttlSeconds, "WHATSAPP");
	}

	private void consumeValidChallenge(String phone, OtpPurpose purpose, Long userId, String rawCode) {
		if (rawCode == null || !rawCode.trim().matches("^[0-9]{6}$")) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter the 6-digit OTP code");
		}
		String code = rawCode.trim();
		Instant now = Instant.now();

		OtpChallenge challenge = (userId == null
				? challenges.findFirstByPhoneAndPurposeAndConsumedAtIsNullOrderByCreatedAtDescIdDesc(phone, purpose)
				: challenges.findFirstByPhoneAndPurposeAndUserIdAndConsumedAtIsNullOrderByCreatedAtDescIdDesc(phone, purpose, userId))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or expired OTP"));

		if (challenge.getExpiresAt().isBefore(now)) {
			challenge.setConsumedAt(now);
			challenges.save(challenge);
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or expired OTP");
		}
		if (challenge.getAttempts() >= challenge.getMaxAttempts()) {
			challenge.setConsumedAt(now);
			challenges.save(challenge);
			throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many invalid attempts. Request a new OTP.");
		}

		String expected = challenge.getCodeHash();
		String actual = hashCode(phone, purpose, userId, code);
		boolean match = MessageDigest.isEqual(
				expected.getBytes(StandardCharsets.UTF_8),
				actual.getBytes(StandardCharsets.UTF_8));
		if (!match) {
			int nextAttempts = challenge.getAttempts() + 1;
			challenge.setAttempts(nextAttempts);
			if (nextAttempts >= challenge.getMaxAttempts()) {
				challenge.setConsumedAt(now);
			}
			challenges.save(challenge);
			if (nextAttempts >= challenge.getMaxAttempts()) {
				throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many invalid attempts. Request a new OTP.");
			}
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or expired OTP");
		}

		challenge.setConsumedAt(now);
		challenges.save(challenge);
	}

	private void clearUnverifiedPhoneClaims(String phone, Long keepUserId) {
		List<UserAccount> unverified = users.findByPhoneAndPhoneVerifiedFalse(phone);
		for (UserAccount other : unverified) {
			if (keepUserId == null || !keepUserId.equals(other.getId())) {
				other.setPhone(null);
				other.setPhoneVerified(false);
				users.save(other);
			}
		}
	}

	private String hashCode(String phone, OtpPurpose purpose, Long userId, String code) {
		String payload = phone + ":" + purpose.name() + ":" + (userId == null ? "" : userId) + ":" + code;
		try {
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(pepperBytes, "HmacSHA256"));
			return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("Could not hash OTP", e);
		}
	}

	private String normalizeOptionalEmail(String rawEmail) {
		if (rawEmail == null || rawEmail.isBlank()) {
			return null;
		}
		return rawEmail.trim().toLowerCase(Locale.ROOT);
	}

	private String defaultShopperName(String phone) {
		String suffix = phone.length() >= 4 ? phone.substring(phone.length() - 4) : phone;
		return "Shopper " + suffix;
	}
}
