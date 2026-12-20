package com.kkart.user_service.util;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PhoneNumberNormalizerTest {
	@Test
	void normalizesIndianAndInternationalNumbersToE164() {
		assertEquals("+919876543210", PhoneNumberNormalizer.normalize("9876543210", "+91"));
		assertEquals("+919876543210", PhoneNumberNormalizer.normalize("09876543210", "+91"));
		assertEquals("+919876543210", PhoneNumberNormalizer.normalize("+91 98765-43210", "+91"));
		assertEquals("+14155552671", PhoneNumberNormalizer.normalize("+1 (415) 555-2671", "+91"));
		assertEquals("+447700900123", PhoneNumberNormalizer.normalize("00447700900123", "+91"));
	}

	@Test
	void detectsPhoneLikeIdentifiers() {
		assertTrue(PhoneNumberNormalizer.looksLikePhone("+91 98765 43210"));
		assertTrue(PhoneNumberNormalizer.looksLikePhone("9876543210"));
		assertFalse(PhoneNumberNormalizer.looksLikePhone("user@example.com"));
		assertFalse(PhoneNumberNormalizer.looksLikePhone("abc12345"));
	}

	@Test
	void rejectsInvalidPhoneNumbers() {
		assertThrows(IllegalArgumentException.class, () -> PhoneNumberNormalizer.normalize("12345", "+91"));
		assertThrows(IllegalArgumentException.class, () -> PhoneNumberNormalizer.normalize("not-a-phone", "+91"));
	}
}
