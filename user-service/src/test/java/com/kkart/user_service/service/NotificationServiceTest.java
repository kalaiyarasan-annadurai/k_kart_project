package com.kkart.user_service.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.kkart.user_service.entity.UserNotification;
import com.kkart.user_service.repository.UserNotificationRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {
	@Mock UserNotificationRepository notifications;
	NotificationService service;

	@BeforeEach
	void setUp() {
		service = new NotificationService(notifications, "test-service-api-key-secret-value-32-plus");
	}

	@Test
	void validatesServiceKeyAndCreatesNotification() {
		assertTrue(service.isValidServiceKey("test-service-api-key-secret-value-32-plus"));
		assertFalse(service.isValidServiceKey("wrong-key"));

		when(notifications.save(any(UserNotification.class))).thenAnswer(inv -> {
			UserNotification entity = inv.getArgument(0);
			ReflectionTestUtils.setField(entity, "id", 11L);
			return entity;
		});

		var item = service.createInternal(8L, "ORDER", "Order placed", "Order ORD-1 placed", "/orders");
		assertEquals(11L, item.id());
		assertFalse(item.read());
		assertEquals("/orders", item.link());
	}

	@Test
	void listsFeedAndMarksOwnedNotificationRead() {
		UserNotification entity = new UserNotification();
		ReflectionTestUtils.setField(entity, "id", 5L);
		entity.setUserId(8L);
		entity.setType("REVIEW");
		entity.setTitle("New reply");
		entity.setMessage("Someone replied");
		entity.setRead(false);

		when(notifications.findTop30ByUserIdOrderByCreatedAtDescIdDesc(8L)).thenReturn(List.of(entity));
		when(notifications.countByUserIdAndReadFalse(8L)).thenReturn(1L);
		when(notifications.findByIdAndUserId(5L, 8L)).thenReturn(Optional.of(entity));
		when(notifications.save(any(UserNotification.class))).thenAnswer(inv -> inv.getArgument(0));
		when(notifications.findByIdAndUserId(5L, 99L)).thenReturn(Optional.empty());

		var feed = service.listForUser(8L);
		assertEquals(1L, feed.unreadCount());
		assertEquals(1, feed.items().size());

		var read = service.markRead(8L, 5L);
		assertTrue(read.read());

		ResponseStatusException err = assertThrows(ResponseStatusException.class, () -> service.markRead(99L, 5L));
		assertEquals(HttpStatus.NOT_FOUND, err.getStatusCode());
	}
}
