package com.kkart.user_service.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "delivery_addresses", indexes = @Index(name = "idx_delivery_address_user", columnList = "user_id"))
public class DeliveryAddress {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	@Column(name = "user_id", nullable = false)
	private Long userId;
	@Column(nullable = false, length = 30)
	private String label;
	@Column(nullable = false, length = 100)
	private String recipient;
	@Column(nullable = false, length = 30)
	private String phone;
	@Column(nullable = false, length = 180)
	private String line1;
	@Column(length = 180)
	private String line2;
	@Column(nullable = false, length = 80)
	private String city;
	@Column(nullable = false, length = 80)
	private String state;
	@Column(nullable = false, length = 12)
	private String postalCode;
	@Column(nullable = false, length = 60)
	private String country;
	@Column(nullable = false)
	private boolean defaultAddress;

	public Long getId() {
		return id;
	}

	public Long getUserId() {
		return userId;
	}

	public void setUserId(Long v) {
		userId = v;
	}

	public String getLabel() {
		return label;
	}

	public void setLabel(String v) {
		label = v;
	}

	public String getRecipient() {
		return recipient;
	}

	public void setRecipient(String v) {
		recipient = v;
	}

	public String getPhone() {
		return phone;
	}

	public void setPhone(String v) {
		phone = v;
	}

	public String getLine1() {
		return line1;
	}

	public void setLine1(String v) {
		line1 = v;
	}

	public String getLine2() {
		return line2;
	}

	public void setLine2(String v) {
		line2 = v;
	}

	public String getCity() {
		return city;
	}

	public void setCity(String v) {
		city = v;
	}

	public String getState() {
		return state;
	}

	public void setState(String v) {
		state = v;
	}

	public String getPostalCode() {
		return postalCode;
	}

	public void setPostalCode(String v) {
		postalCode = v;
	}

	public String getCountry() {
		return country;
	}

	public void setCountry(String v) {
		country = v;
	}

	public boolean isDefaultAddress() {
		return defaultAddress;
	}

	public void setDefaultAddress(boolean v) {
		defaultAddress = v;
	}
}
