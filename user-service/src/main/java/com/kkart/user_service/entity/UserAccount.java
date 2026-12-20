package com.kkart.user_service.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "user_accounts", uniqueConstraints = @UniqueConstraint(columnNames = "email"))
public class UserAccount {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	@Column(length = 320)
	private String email;
	@Column(nullable = false, length = 100)
	private String fullName;
	@Column(length = 30)
	private String phone;
	@Column(name = "phone_verified", nullable = false)
	private boolean phoneVerified = false;
	@Column(length = 100)
	private String passwordHash;
	@Column(nullable = false, length = 20)
	private String role;
	@Column(nullable = false)
	private Instant createdAt;

	@PrePersist
	void create() {
		createdAt = Instant.now();
	}

	public Long getId() {
		return id;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String v) {
		email = v;
	}

	public String getFullName() {
		return fullName;
	}

	public void setFullName(String v) {
		fullName = v;
	}

	public String getPhone() {
		return phone;
	}

	public void setPhone(String v) {
		phone = v;
	}

	public boolean isPhoneVerified() {
		return phoneVerified;
	}

	public void setPhoneVerified(boolean v) {
		phoneVerified = v;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public void setPasswordHash(String v) {
		passwordHash = v;
	}

	public String getRole() {
		return role;
	}

	public void setRole(String v) {
		role = v;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
