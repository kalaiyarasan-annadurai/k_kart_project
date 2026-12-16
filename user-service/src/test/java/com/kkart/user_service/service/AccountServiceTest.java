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
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {
    @Mock UserAccountRepository users;
    @Mock PasswordEncoder passwords;
    @InjectMocks AccountService service;

    @Test void registrationNormalizesEmailAndHashesPassword() {
        when(users.existsByEmailIgnoreCase("shopper@example.com")).thenReturn(false);
        when(passwords.encode("secure-password")).thenReturn("password-hash");
        when(users.save(any(UserAccount.class))).thenAnswer(invocation -> {
            UserAccount account = invocation.getArgument(0);
            ReflectionTestUtils.setField(account, "id", 10L);
            return account;
        });
        var response = service.register(new RegisterRequest(" Shopper@Example.com ", " Shopper ", "secure-password"));
        assertEquals("shopper@example.com", response.user().email());
        verify(passwords).encode("secure-password");
        verify(users).save(argThat(account -> "password-hash".equals(account.getPasswordHash()) && "Shopper".equals(account.getFullName())));
    }

    @Test void loginRejectsAnIncorrectPassword() {
        UserAccount account = new UserAccount();
        account.setEmail("shopper@example.com");
        account.setPasswordHash("stored-hash");
        when(users.findByEmailIgnoreCase("shopper@example.com")).thenReturn(Optional.of(account));
        when(passwords.matches("wrong-password", "stored-hash")).thenReturn(false);
        assertThrows(IllegalArgumentException.class, () -> service.login(new LoginRequest("shopper@example.com", "wrong-password")));
    }
}
