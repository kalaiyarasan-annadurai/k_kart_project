package com.kkart.user_service.service;

import com.kkart.user_service.entity.OtpPurpose;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.whatsapp.provider", havingValue = "log", matchIfMissing = true)
public class DevLogWhatsAppOtpSender implements WhatsAppOtpSender {
	private static final Logger log = LoggerFactory.getLogger(DevLogWhatsAppOtpSender.class);

	@Override
	public void sendOtp(String e164Phone, String code, OtpPurpose purpose, int ttlSeconds) {
		log.info("[DEV WhatsApp OTP] to={} purpose={} code={} expires_in={}s", e164Phone, purpose, code, ttlSeconds);
	}
}
