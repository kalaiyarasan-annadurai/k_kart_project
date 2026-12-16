package com.kkart.cart_service.repository;
import com.kkart.cart_service.entity.Cart; import org.springframework.data.jpa.repository.JpaRepository;
public interface CartRepository extends JpaRepository<Cart,String> {}
