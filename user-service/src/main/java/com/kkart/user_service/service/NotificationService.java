package com.kkart.user_service.service;

import com.kkart.user_service.entity.UserNotification;
import com.kkart.user_service.repository.UserNotificationRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class NotificationService {
	private final UserNotificationRepository notifications;
	private final String serviceApiKey;

	public NotificationService(
			UserNotificationRepository notifications,
			@Value("${app.service-api-key}") String serviceApiKey) {
		if (serviceApiKey.getBytes(StandardCharsets.UTF_8).length < 32) {
			throw new IllegalStateException("SERVICE_API_KEY must contain at least 32 UTF-8 bytes");
		}
		this.notifications = notifications;
		this.serviceApiKey = serviceApiKey;
	}

	public boolean isValidServiceKey(String suppliedKey) {
		byte[] expected = serviceApiKey.getBytes(StandardCharsets.UTF_8);
		byte[] supplied = suppliedKey == null ? new byte[0] : suppliedKey.getBytes(StandardCharsets.UTF_8);
		return MessageDigest.isEqual(expected, supplied);
	}

	@Transactional(readOnly = true)
	public NotificationFeed listForUser(Long userId) {
		List<NotificationItem> items = notifications.findTop30ByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
				.map(this::toItem)
				.toList();
		long unread = notifications.countByUserIdAndReadFalse(userId);
		return new NotificationFeed(unread, items);
	}

	public NotificationItem createInternal(Long userId, String type, String title, String message, String link) {
		UserNotification entity = new UserNotification();
		entity.setUserId(userId);
		entity.setType(trim(type, 30, "SYSTEM"));
		entity.setTitle(trim(title, 120, "Notification"));
		entity.setMessage(trim(message, 500, ""));
		entity.setLink(link == null || link.isBlank() ? null : trim(link, 255, ""));
		entity.setRead(false);
		return toItem(notifications.save(entity));
	}

	public NotificationItem markRead(Long userId, Long notificationId) {
		UserNotification entity = notifications.findByIdAndUserId(notificationId, userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
		if (!entity.isRead()) {
			entity.setRead(true);
			entity = notifications.save(entity);
		}
		return toItem(entity);
	}

	public void markAllRead(Long userId) {
		notifications.markAllRead(userId);
	}

	private String trim(String value, int max, String fallback) {
		String cleaned = value == null ? "" : value.trim();
		if (cleaned.isEmpty()) {
			cleaned = fallback;
		}
		return cleaned.length() > max ? cleaned.substring(0, max) : cleaned;
	}

	private NotificationItem toItem(UserNotification entity) {
		return new NotificationItem(
				entity.getId(),
				entity.getType(),
				entity.getTitle(),
				entity.getMessage(),
				entity.getLink(),
				entity.isRead(),
				entity.getCreatedAt());
	}

	public record NotificationItem(
			Long id,
			String type,
			String title,
			String message,
			String link,
			boolean read,
			Instant createdAt) {
	}

	public record NotificationFeed(long unreadCount, List<NotificationItem> items) {
	}
}
