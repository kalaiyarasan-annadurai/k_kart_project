package com.kkart.user_service.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.kkart.user_service.dto.AccountResponse;
import com.kkart.user_service.dto.AuthResponse;
import com.kkart.user_service.entity.OtpChallenge;
import com.kkart.user_service.entity.OtpPurpose;
import com.kkart.user_service.entity.UserAccount;
import com.kkart.user_service.repository.OtpChallengeRepository;
import com.kkart.user_service.repository.UserAccountRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class OtpServiceTest {
	@Mock OtpChallengeRepository challenges;
	@Mock UserAccountRepository users;
	@Mock AccountService accountService;
	@Mock WhatsAppOtpSender otpSender;
	@Mock PasswordEncoder passwordEncoder;

	private OtpService service;
	private AtomicReference<String> sentCode;
	private AtomicReference<OtpChallenge> savedChallenge;

	@BeforeEach
	void setUp() {
		service = new OtpService(
				challenges, users, accountService, otpSender, passwordEncoder,
				"test-otp-pepper-must-be-long-enough-1234",
				"test-jwt-secret-must-be-long-enough-1234",
				"+91", 300, 60, 5, 5);
		sentCode = new AtomicReference<>();
		savedChallenge = new AtomicReference<>();
	}

	@Test
	void requestAndVerifyLoginOtpAutoCreatesCustomerAccount() {
		when(challenges.findFirstByPhoneAndPurposeOrderByCreatedAtDescIdDesc("+919876543210", OtpPurpose.LOGIN))
				.thenReturn(Optional.empty());
		when(challenges.countByPhoneAndPurposeAndCreatedAtAfter(eq("+919876543210"), eq(OtpPurpose.LOGIN), any()))
				.thenReturn(0L);
		when(challenges.findByPhoneAndPurposeAndConsumedAtIsNull("+919876543210", OtpPurpose.LOGIN))
				.thenReturn(List.of());
		when(challenges.save(any(OtpChallenge.class))).thenAnswer(inv -> {
			OtpChallenge c = inv.getArgument(0);
			savedChallenge.set(c);
			return c;
		});
		doAnswer(inv -> {
			sentCode.set(inv.getArgument(1));
			return null;
		}).when(otpSender).sendOtp(eq("+919876543210"), anyString(), eq(OtpPurpose.LOGIN), eq(300));

		var reqRes = service.requestLoginOtp("98765 43210");
		assertEquals("WHATSAPP", reqRes.deliveryChannel());
		assertNotNull(sentCode.get());
		assertTrue(sentCode.get().matches("^[0-9]{6}$"));
		assertNotEquals(sentCode.get(), savedChallenge.get().getCodeHash());

		when(challenges.findFirstByPhoneAndPurposeAndConsumedAtIsNullOrderByCreatedAtDescIdDesc("+919876543210", OtpPurpose.LOGIN))
				.thenReturn(Optional.of(savedChallenge.get()));
		when(users.findByPhoneAndPhoneVerifiedTrue("+919876543210")).thenReturn(Optional.empty());
		when(users.findByPhoneAndPhoneVerifiedFalse("+919876543210")).thenReturn(List.of());
		when(users.save(any(UserAccount.class))).thenAnswer(inv -> {
			UserAccount u = inv.getArgument(0);
			ReflectionTestUtils.setField(u, "id", 42L);
			return u;
		});
		when(accountService.issueAuthResponse(any(UserAccount.class))).thenAnswer(inv -> {
			UserAccount u = inv.getArgument(0);
			return new AuthResponse("jwt-otp", new AccountResponse(u.getId(), u.getEmail(), u.getFullName(), u.getRole(), Instant.now(), u.getPhone(), u.isPhoneVerified(), false));
		});

		var auth = service.verifyLoginOtp("+919876543210", sentCode.get());
		assertEquals("jwt-otp", auth.token());
		assertEquals("CUSTOMER", auth.user().role());
		assertEquals("+919876543210", auth.user().phone());
		assertTrue(auth.user().phoneVerified());
		assertFalse(auth.user().hasPassword());
		assertNotNull(savedChallenge.get().getConsumedAt());
	}

	@Test
	void wrongOtpIncrementsAttemptsAndLocksOutAfterMaxAttempts() {
		when(challenges.findFirstByPhoneAndPurposeOrderByCreatedAtDescIdDesc("+919876543210", OtpPurpose.LOGIN))
				.thenReturn(Optional.empty());
		when(challenges.countByPhoneAndPurposeAndCreatedAtAfter(eq("+919876543210"), eq(OtpPurpose.LOGIN), any()))
				.thenReturn(0L);
		when(challenges.findByPhoneAndPurposeAndConsumedAtIsNull("+919876543210", OtpPurpose.LOGIN))
				.thenReturn(List.of());
		when(challenges.save(any(OtpChallenge.class))).thenAnswer(inv -> {
			OtpChallenge c = inv.getArgument(0);
			savedChallenge.set(c);
			return c;
		});
		doAnswer(inv -> {
			sentCode.set(inv.getArgument(1));
			return null;
		}).when(otpSender).sendOtp(anyString(), anyString(), any(), anyInt());

		service.requestLoginOtp("+919876543210");
		String wrongCode = "000000".equals(sentCode.get()) ? "111111" : "000000";

		when(challenges.findFirstByPhoneAndPurposeAndConsumedAtIsNullOrderByCreatedAtDescIdDesc("+919876543210", OtpPurpose.LOGIN))
				.thenAnswer(inv -> Optional.ofNullable(savedChallenge.get()));

		for (int i = 1; i <= 4; i++) {
			ResponseStatusException ex = assertThrows(ResponseStatusException.class,
					() -> service.verifyLoginOtp("+919876543210", wrongCode));
			assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
			assertEquals(i, savedChallenge.get().getAttempts());
			assertNull(savedChallenge.get().getConsumedAt());
		}

		ResponseStatusException locked = assertThrows(ResponseStatusException.class,
				() -> service.verifyLoginOtp("+919876543210", wrongCode));
		assertEquals(HttpStatus.TOO_MANY_REQUESTS, locked.getStatusCode());
		assertNotNull(savedChallenge.get().getConsumedAt());
	}

	@Test
	void requestEnforcesCooldownAndHourlyLimit() {
		OtpChallenge recent = new OtpChallenge();
		recent.setCreatedAt(Instant.now().minusSeconds(10));
		when(challenges.findFirstByPhoneAndPurposeOrderByCreatedAtDescIdDesc("+919876543210", OtpPurpose.LOGIN))
				.thenReturn(Optional.of(recent));

		ResponseStatusException cooldownEx = assertThrows(ResponseStatusException.class,
				() -> service.requestLoginOtp("+919876543210"));
		assertEquals(HttpStatus.TOO_MANY_REQUESTS, cooldownEx.getStatusCode());
	}

	@Test
	void verifyPhoneOtpLinksPhoneAndClearsStaleUnverifiedClaim() {
		UserAccount owner = new UserAccount();
		ReflectionTestUtils.setField(owner, "id", 10L);
		owner.setEmail("owner@example.com");
		owner.setFullName("Owner");
		owner.setRole("CUSTOMER");

		UserAccount stale = new UserAccount();
		ReflectionTestUtils.setField(stale, "id", 99L);
		stale.setPhone("+919876543210");
		stale.setPhoneVerified(false);

		when(users.findById(10L)).thenReturn(Optional.of(owner));
		when(users.existsByPhoneAndPhoneVerifiedTrueAndIdNot("+919876543210", 10L)).thenReturn(false);
		when(challenges.findFirstByPhoneAndPurposeOrderByCreatedAtDescIdDesc("+919876543210", OtpPurpose.VERIFY_PHONE))
				.thenReturn(Optional.empty());
		when(challenges.countByPhoneAndPurposeAndCreatedAtAfter(eq("+919876543210"), eq(OtpPurpose.VERIFY_PHONE), any()))
				.thenReturn(0L);
		when(challenges.findByPhoneAndPurposeAndConsumedAtIsNull("+919876543210", OtpPurpose.VERIFY_PHONE))
				.thenReturn(List.of());
		when(challenges.save(any(OtpChallenge.class))).thenAnswer(inv -> {
			OtpChallenge c = inv.getArgument(0);
			savedChallenge.set(c);
			return c;
		});
		doAnswer(inv -> {
			sentCode.set(inv.getArgument(1));
			return null;
		}).when(otpSender).sendOtp(anyString(), anyString(), any(), anyInt());

		service.requestPhoneVerifyOtp(10L, "9876543210");

		when(challenges.findFirstByPhoneAndPurposeAndUserIdAndConsumedAtIsNullOrderByCreatedAtDescIdDesc(
				"+919876543210", OtpPurpose.VERIFY_PHONE, 10L))
				.thenReturn(Optional.of(savedChallenge.get()));
		when(users.findByPhoneAndPhoneVerifiedFalse("+919876543210")).thenReturn(List.of(stale));
		when(users.save(any(UserAccount.class))).thenAnswer(inv -> inv.getArgument(0));
		when(accountService.toAccountResponse(owner))
				.thenReturn(new AccountResponse(10L, "owner@example.com", "Owner", "CUSTOMER", Instant.now(), "+919876543210", true, true));

		var updated = service.verifyPhoneOtp(10L, "9876543210", sentCode.get());
		assertTrue(updated.phoneVerified());
		assertNull(stale.getPhone());
		assertTrue(owner.isPhoneVerified());
	}

	@Test
	void registerOtpCreatesVerifiedPhoneAccountWithOptionalEmailAndPassword() {
		when(users.findByPhoneAndPhoneVerifiedTrue("+919876543210")).thenReturn(Optional.empty());
		when(users.existsByEmailIgnoreCase("new@example.com")).thenReturn(false);
		when(challenges.findFirstByPhoneAndPurposeOrderByCreatedAtDescIdDesc("+919876543210", OtpPurpose.REGISTER))
				.thenReturn(Optional.empty());
		when(challenges.countByPhoneAndPurposeAndCreatedAtAfter(eq("+919876543210"), eq(OtpPurpose.REGISTER), any()))
				.thenReturn(0L);
		when(challenges.findByPhoneAndPurposeAndConsumedAtIsNull("+919876543210", OtpPurpose.REGISTER))
				.thenReturn(List.of());
		when(challenges.save(any(OtpChallenge.class))).thenAnswer(inv -> {
			OtpChallenge c = inv.getArgument(0);
			savedChallenge.set(c);
			return c;
		});
		doAnswer(inv -> {
			sentCode.set(inv.getArgument(1));
			return null;
		}).when(otpSender).sendOtp(eq("+919876543210"), anyString(), eq(OtpPurpose.REGISTER), eq(300));

		var reqRes = service.requestRegisterOtp("9876543210", "New@Example.com");
		assertEquals("WHATSAPP", reqRes.deliveryChannel());

		when(challenges.findFirstByPhoneAndPurposeAndConsumedAtIsNullOrderByCreatedAtDescIdDesc(
				"+919876543210", OtpPurpose.REGISTER)).thenReturn(Optional.of(savedChallenge.get()));
		when(users.findByPhoneAndPhoneVerifiedFalse("+919876543210")).thenReturn(List.of());
		when(passwordEncoder.encode("secret1234")).thenReturn("hashed-pw");
		when(users.save(any(UserAccount.class))).thenAnswer(inv -> {
			UserAccount u = inv.getArgument(0);
			ReflectionTestUtils.setField(u, "id", 77L);
			return u;
		});
		when(accountService.issueAuthResponse(any(UserAccount.class))).thenAnswer(inv -> {
			UserAccount u = inv.getArgument(0);
			return new AuthResponse("reg-jwt", new AccountResponse(u.getId(), u.getEmail(), u.getFullName(),
					u.getRole(), Instant.now(), u.getPhone(), u.isPhoneVerified(), u.getPasswordHash() != null));
		});

		var res = service.verifyRegisterOtp("9876543210", sentCode.get(), "Asha Kumar", " New@Example.com ", "secret1234");
		assertEquals("reg-jwt", res.token());
		assertEquals("Asha Kumar", res.user().fullName());
		assertEquals("new@example.com", res.user().email());
		assertEquals("+919876543210", res.user().phone());
		assertTrue(res.user().phoneVerified());
		assertTrue(res.user().hasPassword());
	}

	@Test
	void registerOtpRejectsAlreadyVerifiedPhone() {
		UserAccount existing = new UserAccount();
		existing.setPhone("+919876543210");
		existing.setPhoneVerified(true);
		when(users.findByPhoneAndPhoneVerifiedTrue("+919876543210")).thenReturn(Optional.of(existing));

		ResponseStatusException ex = assertThrows(ResponseStatusException.class,
				() -> service.requestRegisterOtp("9876543210", null));
		assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
	}
}
