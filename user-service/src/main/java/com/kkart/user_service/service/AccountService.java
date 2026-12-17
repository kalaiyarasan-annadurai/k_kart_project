package com.kkart.user_service.service;

import com.kkart.user_service.dto.*;
import com.kkart.user_service.entity.UserAccount;
import com.kkart.user_service.repository.UserAccountRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Locale;

@Service
public class AccountService {
	private final UserAccountRepository users;
	private final PasswordEncoder passwords;
	private final JwtEncoder jwtEncoder;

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
		u.setRole("CUSTOMER");
		return response(users.save(u));
	}

	@Transactional(readOnly = true)
	public AuthResponse login(LoginRequest r) {
		UserAccount u = users.findByEmailIgnoreCase(r.email().trim())
				.orElseThrow(() -> new IllegalArgumentException("Email or password is incorrect"));
		if (!passwords.matches(r.password(), u.getPasswordHash()))
			throw new IllegalArgumentException("Email or password is incorrect");
		return response(u);
	}

	@Transactional(readOnly = true)
	public AccountResponse byEmail(String email) {
		return users.findByEmailIgnoreCase(email).map(this::account)
				.orElseThrow(() -> new IllegalArgumentException("Account not found"));
	}

	@Transactional
	public AccountResponse update(String email, String fullName, String phone) {
		UserAccount u = users.findByEmailIgnoreCase(email)
				.orElseThrow(() -> new IllegalArgumentException("Account not found"));
		if (fullName == null || fullName.isBlank() || fullName.trim().length() > 100)
			throw new IllegalArgumentException("Enter a name up to 100 characters");
		if (phone != null && !phone.isBlank() && !phone.trim().matches("[+0-9() -]{7,30}"))
			throw new IllegalArgumentException("Enter a valid phone number");
		u.setFullName(fullName.trim());
		u.setPhone(phone == null || phone.isBlank() ? null : phone.trim());
		return account(u);
	}

	private AuthResponse response(UserAccount u) {
		Instant issuedAt = Instant.now();
		JwtClaimsSet claims = JwtClaimsSet.builder().issuer("kkart-user-service").subject(u.getEmail())
				.issuedAt(issuedAt).expiresAt(issuedAt.plusSeconds(28800)).claim("uid", u.getId())
				.claim("name", u.getFullName()).claim("roles", java.util.List.of(u.getRole())).build();
		String token = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
				.getTokenValue();
		return new AuthResponse(token, account(u));
	}

	private AccountResponse account(UserAccount u) {
		return new AccountResponse(u.getId(), u.getEmail(), u.getFullName(), u.getRole(), u.getCreatedAt(),
				u.getPhone());
	}
}
