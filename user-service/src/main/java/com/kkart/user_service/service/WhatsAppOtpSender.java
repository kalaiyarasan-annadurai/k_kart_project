package com.kkart.user_service.service;

import com.kkart.user_service.entity.OtpPurpose;

public interface WhatsAppOtpSender {
	void sendOtp(String e164Phone, String code, OtpPurpose purpose, int ttlSeconds);
}
