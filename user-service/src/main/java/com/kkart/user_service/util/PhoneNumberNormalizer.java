package com.kkart.user_service.util;

import java.util.regex.Pattern;

public final class PhoneNumberNormalizer {
	private static final Pattern E164 = Pattern.compile("^\\+[1-9][0-9]{7,14}$");
	private static final Pattern PHONE_CHARS = Pattern.compile("^[+0-9() .-]+$");

	private PhoneNumberNormalizer() {
	}

	public static boolean looksLikePhone(String input) {
		if (input == null) {
			return false;
		}
		String trimmed = input.trim();
		if (trimmed.isEmpty() || trimmed.contains("@") || !PHONE_CHARS.matcher(trimmed).matches()) {
			return false;
		}
		long digits = trimmed.chars().filter(Character::isDigit).count();
		return digits >= 8 && digits <= 15;
	}

	public static String normalize(String raw, String defaultCountryCode) {
		if (raw == null || raw.isBlank()) {
			throw new IllegalArgumentException("Enter a valid phone number");
		}
		String trimmed = raw.trim();
		if (!PHONE_CHARS.matcher(trimmed).matches()) {
			throw new IllegalArgumentException("Enter a valid phone number with country code");
		}

		String compact = trimmed.replaceAll("[() .-]", "");
		String candidate;
		if (compact.startsWith("+")) {
			candidate = compact;
		} else if (compact.startsWith("00") && compact.length() > 2) {
			candidate = "+" + compact.substring(2);
		} else {
			String cc = normalizeCountryCode(defaultCountryCode);
			String digits = compact.startsWith("0") && compact.length() == 11 ? compact.substring(1) : compact;
			if (digits.length() == 10) {
				candidate = cc + digits;
			} else if (digits.length() >= 11 && digits.length() <= 15 && digits.startsWith(cc.substring(1))) {
				candidate = "+" + digits;
			} else {
				throw new IllegalArgumentException("Enter a valid phone number with country code (e.g. +919876543210)");
			}
		}

		if (!E164.matcher(candidate).matches()) {
			throw new IllegalArgumentException("Enter a valid phone number with country code (e.g. +919876543210)");
		}
		return candidate;
	}

	private static String normalizeCountryCode(String defaultCountryCode) {
		if (defaultCountryCode == null || defaultCountryCode.isBlank()) {
			return "+91";
		}
		String cc = defaultCountryCode.trim();
		if (!cc.startsWith("+")) {
			cc = "+" + cc;
		}
		return cc.matches("^\\+[1-9][0-9]{0,3}$") ? cc : "+91";
	}
}
