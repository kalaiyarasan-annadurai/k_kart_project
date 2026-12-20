package com.kkart.user_service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {
	@Bean
	SecurityFilterChain security(HttpSecurity http, JwtAuthenticationConverter converter) throws Exception {
		return http.csrf(csrf -> csrf.disable())
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(auth -> auth
						.requestMatchers("/health", "/actuator/health",
								"/api/v1/auth/register", "/api/v1/auth/login",
								"/api/v1/auth/otp/request", "/api/v1/auth/otp/verify",
								"/api/v1/auth/register/otp/request", "/api/v1/auth/register/otp/verify",
								"/api/users/auth/register", "/api/users/auth/login",
								"/api/users/auth/otp/request", "/api/users/auth/otp/verify",
								"/api/users/auth/register/otp/request", "/api/users/auth/register/otp/verify",
								"/api/v1/users/internal/notifications")
						.permitAll().anyRequest().authenticated())
				.oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(converter))).build();
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}
}
