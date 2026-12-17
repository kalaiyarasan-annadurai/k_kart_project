package com.kkart.user_service.controller;

import com.kkart.user_service.dto.*;
import com.kkart.user_service.entity.DeliveryAddress;
import com.kkart.user_service.repository.DeliveryAddressRepository;
import com.kkart.user_service.service.AccountService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class AccountController {
	private final AccountService accounts;
	private final DeliveryAddressRepository addresses;

	public AccountController(AccountService accounts, DeliveryAddressRepository addresses) {
		this.accounts = accounts;
		this.addresses = addresses;
	}

	@PostMapping({ "/api/v1/auth/register", "/api/users/auth/register" })
	public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(accounts.register(request));
	}

	@PostMapping({ "/api/v1/auth/login", "/api/users/auth/login" })
	public AuthResponse login(@Valid @RequestBody LoginRequest request) {
		return accounts.login(request);
	}

	@GetMapping({ "/api/v1/users/me", "/api/users/me" })
	public AccountResponse me(@AuthenticationPrincipal Jwt jwt) {
		return accounts.byEmail(jwt.getSubject());
	}

	@PutMapping({ "/api/v1/users/me", "/api/users/me" })
	public AccountResponse updateMe(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ProfileUpdate body) {
		return accounts.update(jwt.getSubject(), body.fullName(), body.phone());
	}

	@GetMapping("/api/v1/users/me/addresses")
	public List<DeliveryAddress> addresses(@AuthenticationPrincipal Jwt jwt) {
		return addresses.findByUserIdOrderByDefaultAddressDescIdDesc(userId(jwt));
	}

	@PostMapping("/api/v1/users/me/addresses")
	public ResponseEntity<DeliveryAddress> addAddress(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody AddressInput input) {
		Long uid = userId(jwt);
		DeliveryAddress address = new DeliveryAddress();
		apply(address, input);
		address.setUserId(uid);
		if (input.defaultAddress() || addresses.findByUserIdOrderByDefaultAddressDescIdDesc(uid).isEmpty())
			setDefault(uid, address);
		return ResponseEntity.status(HttpStatus.CREATED).body(addresses.save(address));
	}

	@PutMapping("/api/v1/users/me/addresses/{id}")
	public DeliveryAddress updateAddress(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody AddressInput input) {
		Long uid = userId(jwt);
		DeliveryAddress address = owned(uid, id);
		apply(address, input);
		if (input.defaultAddress())
			setDefault(uid, address);
		return addresses.save(address);
	}

	@DeleteMapping("/api/v1/users/me/addresses/{id}")
	public ResponseEntity<Void> deleteAddress(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		Long uid = userId(jwt);
		DeliveryAddress address = owned(uid, id);
		boolean wasDefault = address.isDefaultAddress();
		addresses.delete(address);
		if (wasDefault)
			addresses.findByUserIdOrderByDefaultAddressDescIdDesc(uid).stream().findFirst().ifPresent(first -> {
				first.setDefaultAddress(true);
				addresses.save(first);
			});
		return ResponseEntity.noContent().build();
	}

	private Long userId(Jwt jwt) {
		Object id = jwt.getClaim("uid");
		if (!(id instanceof Number n))
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid account token");
		return n.longValue();
	}

	private DeliveryAddress owned(Long uid, Long id) {
		return addresses.findByIdAndUserId(id, uid)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Address not found"));
	}

	private void apply(DeliveryAddress a, AddressInput i) {
		a.setLabel(clean(i.label()));
		a.setRecipient(clean(i.recipient()));
		a.setPhone(clean(i.phone()));
		a.setLine1(clean(i.line1()));
		a.setLine2(clean(i.line2()));
		a.setCity(clean(i.city()));
		a.setState(clean(i.state()));
		a.setPostalCode(clean(i.postalCode()));
		a.setCountry(clean(i.country()));
		a.setDefaultAddress(i.defaultAddress());
	}

	private void setDefault(Long uid, DeliveryAddress selected) {
		addresses.findByUserIdOrderByDefaultAddressDescIdDesc(uid).forEach(a -> {
			a.setDefaultAddress(false);
			addresses.save(a);
		});
		selected.setDefaultAddress(true);
	}

	private String clean(String s) {
		return s == null ? "" : s.trim();
	}

	public record ProfileUpdate(@NotBlank @Size(max = 100) String fullName, @Size(max = 30) String phone) {
	}

	public record AddressInput(
			@NotBlank @Size(max = 30) String label,
			@NotBlank @Size(max = 100) String recipient,
			@NotBlank @Size(max = 30) String phone,
			@NotBlank @Size(max = 180) String line1,
			@Size(max = 180) String line2,
			@NotBlank @Size(max = 80) String city,
			@NotBlank @Size(max = 80) String state,
			@NotBlank @Size(max = 12) String postalCode,
			@NotBlank @Size(max = 60) String country,
			boolean defaultAddress) {
	}
}
