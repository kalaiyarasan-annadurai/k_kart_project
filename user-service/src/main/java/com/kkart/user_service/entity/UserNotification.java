package com.kkart.user_service.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
		name = "user_notifications",
		indexes = @Index(name = "idx_user_notifications_user_created", columnList = "user_id, created_at"))
public class UserNotification {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "user_id", nullable = false)
	private Long userId;

	@Column(nullable = false, length = 30)
	private String type;

	@Column(nullable = false, length = 120)
	private String title;

	@Column(nullable = false, length = 500)
	private String message;

	@Column(length = 255)
	private String link;

	@Column(name = "is_read", nullable = false)
	private boolean read = false;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@PrePersist
	void prePersist() {
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}

	public Long getId() { return id; }
	public Long getUserId() { return userId; }
	public void setUserId(Long userId) { this.userId = userId; }
	public String getType() { return type; }
	public void setType(String type) { this.type = type; }
	public String getTitle() { return title; }
	public void setTitle(String title) { this.title = title; }
	public String getMessage() { return message; }
	public void setMessage(String message) { this.message = message; }
	public String getLink() { return link; }
	public void setLink(String link) { this.link = link; }
	public boolean isRead() { return read; }
	public void setRead(boolean read) { this.read = read; }
	public Instant getCreatedAt() { return createdAt; }
}
