package com.kkart.user_service.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;

import com.kkart.user_service.dto.LoginRequest;
import com.kkart.user_service.dto.RegisterRequest;
import com.kkart.user_service.entity.UserAccount;
import com.kkart.user_service.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import java.time.Instant;
import java.util.List;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {
    @Mock UserAccountRepository users;
    @Mock PasswordEncoder passwords;
    @Mock JwtEncoder jwtEncoder;
    @InjectMocks AccountService service;

    @Test void registrationNormalizesEmailAndHashesPassword() {
        when(users.existsByEmailIgnoreCase("shopper@example.com")).thenReturn(false);
        when(passwords.encode("secure-password")).thenReturn("password-hash");
        when(jwtEncoder.encode(any(JwtEncoderParameters.class))).thenReturn(Jwt.withTokenValue("signed-test-token").header("alg", "HS256").subject("shopper@example.com").claim("uid", 10L).claim("roles", List.of("CUSTOMER")).issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(3600)).build());
        when(users.save(any(UserAccount.class))).thenAnswer(invocation -> {
            UserAccount account = invocation.getArgument(0);
            ReflectionTestUtils.setField(account, "id", 10L);
            return account;
        });
        var response = service.register(new RegisterRequest(" Shopper@Example.com ", " Shopper ", "secure-password"));
        assertEquals("shopper@example.com", response.user().email());
        assertEquals("signed-test-token", response.token());
        verify(passwords).encode("secure-password");
        verify(users).save(argThat(account -> "password-hash".equals(account.getPasswordHash()) && "Shopper".equals(account.getFullName())));
    }

    @Test void publicRegistrationCannotGrantAdministratorRole() {
        when(users.existsByEmailIgnoreCase("admin@kkart.local")).thenReturn(false);
        when(passwords.encode("secure-password")).thenReturn("password-hash");
        when(jwtEncoder.encode(any(JwtEncoderParameters.class))).thenReturn(Jwt.withTokenValue("signed-test-token").header("alg", "HS256").subject("admin@kkart.local").claim("uid", 11L).claim("roles", List.of("CUSTOMER")).issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(3600)).build());
        when(users.save(any(UserAccount.class))).thenAnswer(invocation -> { UserAccount account=invocation.getArgument(0); ReflectionTestUtils.setField(account,"id",11L); return account; });
        var response=service.register(new RegisterRequest("admin@kkart.local", "Admin Candidate", "secure-password"));
        assertEquals("CUSTOMER", response.user().role());
    }

    @Test void loginRejectsAnIncorrectPassword() {
        UserAccount account = new UserAccount();
        account.setEmail("shopper@example.com");
        account.setPasswordHash("stored-hash");
        when(users.findByEmailIgnoreCase("shopper@example.com")).thenReturn(Optional.of(account));
        when(passwords.matches("wrong-password", "stored-hash")).thenReturn(false);
        assertThrows(IllegalArgumentException.class, () -> service.login(new LoginRequest("shopper@example.com", "wrong-password")));
    }

    @Test void loginAcceptsVerifiedPhoneNumberWithCorrectPassword() {
        UserAccount account = new UserAccount();
        ReflectionTestUtils.setField(account, "id", 15L);
        account.setEmail("phoneuser@example.com");
        account.setFullName("Phone User");
        account.setPhone("+919876543210");
        account.setPhoneVerified(true);
        account.setPasswordHash("stored-hash");
        account.setRole("CUSTOMER");
        when(users.findByPhoneAndPhoneVerifiedTrue("+919876543210")).thenReturn(Optional.of(account));
        when(passwords.matches("secure-password", "stored-hash")).thenReturn(true);
        when(jwtEncoder.encode(any(JwtEncoderParameters.class))).thenReturn(
                Jwt.withTokenValue("phone-token").header("alg", "HS256").subject("phoneuser@example.com")
                        .claim("uid", 15L).claim("roles", List.of("CUSTOMER"))
                        .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(3600)).build());

        var response = service.login(new LoginRequest("98765 43210", null, "secure-password"));
        assertEquals("phone-token", response.token());
        assertTrue(response.user().phoneVerified());
    }

    @Test void loginRejectsUnverifiedPhoneOrPasswordlessAccount() {
        when(users.findByPhoneAndPhoneVerifiedTrue("+919876543210")).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.login(new LoginRequest("9876543210", null, "secure-password")));

        UserAccount otpOnly = new UserAccount();
        otpOnly.setPhone("+919876543210");
        otpOnly.setPhoneVerified(true);
        otpOnly.setPasswordHash(null);
        when(users.findByPhoneAndPhoneVerifiedTrue("+919876543210")).thenReturn(Optional.of(otpOnly));
        assertThrows(IllegalArgumentException.class, () -> service.login(new LoginRequest("+919876543210", null, "secure-password")));
    }

    @Test void updatingPhoneResetsPhoneVerificationFlag() {
        UserAccount account = new UserAccount();
        ReflectionTestUtils.setField(account, "id", 20L);
        account.setEmail("u@example.com");
        account.setFullName("User");
        account.setPhone("+919876543210");
        account.setPhoneVerified(true);
        account.setRole("CUSTOMER");
        when(users.findById(20L)).thenReturn(Optional.of(account));

        var updated = service.updateById(20L, "User", "9988776655");
        assertEquals("+919988776655", updated.phone());
        assertFalse(updated.phoneVerified());
    }
}
