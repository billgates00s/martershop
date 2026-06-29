package com.sportshop.repository;

import com.sportshop.entity.OrderDeleteHistoryEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface OrderDeleteHistoryRepository extends JpaRepository<OrderDeleteHistoryEntity, Long> {
    
    @Query("SELECT o FROM OrderDeleteHistoryEntity o WHERE " +
           "LOWER(o.orderId) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(o.productName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(o.customerName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(o.phone) LIKE LOWER(CONCAT('%', :search, '%'))")
    Page<OrderDeleteHistoryEntity> findBySearch(String search, Pageable pageable);
}
