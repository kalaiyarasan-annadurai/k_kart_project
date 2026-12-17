package com.kkart.user_service.controller;

import com.kkart.user_service.entity.WishlistItem;
import com.kkart.user_service.repository.WishlistItemRepository;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/users/me/wishlist")
public class WishlistController {
	private final WishlistItemRepository wishlist;

	public WishlistController(WishlistItemRepository wishlist) {
		this.wishlist = wishlist;
	}

	@GetMapping
	public List<Long> getWishlist(@AuthenticationPrincipal Jwt jwt) {
		Long userId = userId(jwt);
		return wishlist.findAllByUserIdOrderByCreatedAtDesc(userId).stream().map(WishlistItem::getProductId).toList();
	}

	@PostMapping
	@Transactional
	public List<Long> add(@RequestBody WishlistRequest body, @AuthenticationPrincipal Jwt jwt) {
		Long userId = userId(jwt);
		if (body == null || body.productId() == null || body.productId() < 1) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid productId is required");
		}
		wishlist.findByUserIdAndProductId(userId, body.productId()).orElseGet(() -> {
			WishlistItem item = new WishlistItem();
			item.setUserId(userId);
			item.setProductId(body.productId());
			return wishlist.save(item);
		});
		return wishlist.findAllByUserIdOrderByCreatedAtDesc(userId).stream().map(WishlistItem::getProductId).toList();
	}

	@DeleteMapping("/{productId}")
	@Transactional
	public List<Long> remove(@PathVariable Long productId, @AuthenticationPrincipal Jwt jwt) {
		Long userId = userId(jwt);
		wishlist.findByUserIdAndProductId(userId, productId).ifPresent(wishlist::delete);
		return wishlist.findAllByUserIdOrderByCreatedAtDesc(userId).stream().map(WishlistItem::getProductId).toList();
	}

	private Long userId(Jwt jwt) {
		Object id = jwt.getClaim("uid");
		if (!(id instanceof Number number))
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid account token");
		return number.longValue();
	}

	public record WishlistRequest(Long productId) {
	}
}
