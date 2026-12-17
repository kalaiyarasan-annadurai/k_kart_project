package com.kkart.order_service.controller;

import com.kkart.order_service.dto.*;
import com.kkart.order_service.service.CouponService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/orders")
public class CouponController {
	private final CouponService service;

	public CouponController(CouponService service) {
		this.service = service;
	}

	@GetMapping("/coupons/active")
	public List<CouponResponse> active() {
		return service.listActive();
	}

	@PostMapping("/coupons/preview")
	public CouponPreviewResponse preview(@Valid @RequestBody CouponPreviewRequest request) {
		return service.preview(request.code(), request.subtotal());
	}

	@GetMapping("/admin/coupons")
	public List<CouponResponse> all() {
		return service.listAll();
	}

	@PostMapping("/admin/coupons")
	public ResponseEntity<CouponResponse> create(@Valid @RequestBody CouponRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
	}

	@PutMapping("/admin/coupons/{id}")
	public CouponResponse update(@PathVariable Long id, @Valid @RequestBody CouponRequest request) {
		return service.update(id, request);
	}

	@DeleteMapping("/admin/coupons/{id}")
	public ResponseEntity<Void> delete(@PathVariable Long id) {
		service.delete(id);
		return ResponseEntity.noContent().build();
	}
}
