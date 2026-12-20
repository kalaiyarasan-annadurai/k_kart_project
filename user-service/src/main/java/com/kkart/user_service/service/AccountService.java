package com.kkart.user_service.service;

import com.kkart.user_service.dto.*;
import com.kkart.user_service.entity.UserAccount;
import com.kkart.user_service.repository.UserAccountRepository;
import com.kkart.user_service.util.PhoneNumberNormalizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {
	private final UserAccountRepository users;
	private final PasswordEncoder passwords;
	private final JwtEncoder jwtEncoder;

	@Value("${app.phone.default-country-code:+91}")
	private String defaultCountryCode = "+91";

	public AccountService(UserAccountRepository u, PasswordEncoder p, JwtEncoder e) {
		users = u;
		passwords = p;
		jwtEncoder = e;
	}

	@Transactional
	public AuthResponse register(RegisterRequest r) {
		String email = r.email().trim().toLowerCase(Locale.ROOT);
		if (users.existsByEmailIgnoreCase(email))
			throw new IllegalArgumentException("An account with this email already exists");
		UserAccount u = new UserAccount();
		u.setEmail(email);
		u.setFullName(r.fullName().trim());
		u.setPasswordHash(passwords.encode(r.password()));
		u.setPhoneVerified(false);
		u.setRole("CUSTOMER");
		return issueAuthResponse(users.save(u));
	}

	@Transactional(readOnly = true)
	public AuthResponse login(LoginRequest r) {
		String identifier = r.resolvedIdentifier();
		if (identifier.isEmpty()) {
			throw new IllegalArgumentException("Enter your email or phone number");
		}

		Optional<UserAccount> candidate;
		if (identifier.contains("@")) {
			candidate = users.findByEmailIgnoreCase(identifier.toLowerCase(Locale.ROOT));
		} else if (PhoneNumberNormalizer.looksLikePhone(identifier)) {
			String normalizedPhone;
			try {
				normalizedPhone = PhoneNumberNormalizer.normalize(identifier, defaultCountryCode);
			} catch (IllegalArgumentException ignored) {
				throw new IllegalArgumentException("Invalid login credentials");
			}
			candidate = users.findByPhoneAndPhoneVerifiedTrue(normalizedPhone);
		} else {
			throw new IllegalArgumentException("Invalid login credentials");
		}

		UserAccount u = candidate.orElseThrow(() -> new IllegalArgumentException("Invalid login credentials"));
		if (u.getPasswordHash() == null || !passwords.matches(r.password(), u.getPasswordHash()))
			throw new IllegalArgumentException("Invalid login credentials");
		return issueAuthResponse(u);
	}

	@Transactional(readOnly = true)
	public AccountResponse byId(Long id) {
		return users.findById(id).map(this::toAccountResponse)
				.orElseThrow(() -> new IllegalArgumentException("Account not found"));
	}

	@Transactional(readOnly = true)
	public AccountResponse byEmail(String email) {
		return users.findByEmailIgnoreCase(email).map(this::toAccountResponse)
				.orElseThrow(() -> new IllegalArgumentException("Account not found"));
	}

	@Transactional
	public AccountResponse updateById(Long id, String fullName, String phone) {
		UserAccount u = users.findById(id)
				.orElseThrow(() -> new IllegalArgumentException("Account not found"));
		applyProfileUpdate(u, fullName, phone);
		return toAccountResponse(u);
	}

	@Transactional
	public AccountResponse update(String email, String fullName, String phone) {
		UserAccount u = users.findByEmailIgnoreCase(email)
				.orElseThrow(() -> new IllegalArgumentException("Account not found"));
		applyProfileUpdate(u, fullName, phone);
		return toAccountResponse(u);
	}

	private void applyProfileUpdate(UserAccount u, String fullName, String phone) {
		if (fullName == null || fullName.isBlank() || fullName.trim().length() > 100)
			throw new IllegalArgumentException("Enter a name up to 100 characters");
		u.setFullName(fullName.trim());

		if (phone == null || phone.isBlank()) {
			u.setPhone(null);
			u.setPhoneVerified(false);
			return;
		}
		String normalized = PhoneNumberNormalizer.normalize(phone, defaultCountryCode);
		if (!normalized.equals(u.getPhone())) {
			u.setPhone(normalized);
			u.setPhoneVerified(false);
		}
	}

	public AuthResponse issueAuthResponse(UserAccount u) {
		Instant issuedAt = Instant.now();
		String subject = u.getEmail() != null && !u.getEmail().isBlank() ? u.getEmail() : "phone:" + u.getId();
		JwtClaimsSet claims = JwtClaimsSet.builder().issuer("kkart-user-service").subject(subject)
				.issuedAt(issuedAt).expiresAt(issuedAt.plusSeconds(28800)).claim("uid", u.getId())
				.claim("name", u.getFullName()).claim("roles", List.of(u.getRole())).build();
		String token = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
				.getTokenValue();
		return new AuthResponse(token, toAccountResponse(u));
	}

	public AccountResponse toAccountResponse(UserAccount u) {
		return new AccountResponse(
				u.getId(),
				u.getEmail(),
				u.getFullName(),
				u.getRole(),
				u.getCreatedAt(),
				u.getPhone(),
				u.isPhoneVerified(),
				u.getPasswordHash() != null && !u.getPasswordHash().isBlank());
	}
}
