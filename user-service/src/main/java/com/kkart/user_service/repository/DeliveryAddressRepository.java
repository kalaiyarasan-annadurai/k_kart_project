package com.kkart.user_service.repository;

import com.kkart.user_service.entity.DeliveryAddress;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryAddressRepository extends JpaRepository<DeliveryAddress, Long> {
	List<DeliveryAddress> findByUserIdOrderByDefaultAddressDescIdDesc(Long userId);

	Optional<DeliveryAddress> findByIdAndUserId(Long id, Long userId);
}
