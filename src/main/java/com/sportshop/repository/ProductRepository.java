package com.sportshop.repository;

import com.sportshop.entity.ProductEntity;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public interface ProductRepository extends JpaRepository<ProductEntity, Long> {
    Page<ProductEntity> findByNameContainingIgnoreCase(String name, Pageable pageable);

    java.util.Optional<ProductEntity> findFirstByName(String name);

    java.util.Optional<ProductEntity> findByProductUrl(String productUrl);

    @Modifying
    @Transactional
    @Query("UPDATE ProductEntity p SET p.views = COALESCE(p.views, 0) + 1 WHERE p.id = :id")
    void incrementViews(@Param("id") Long id);

    List<ProductEntity> findTop10ByOrderByViewsDesc();
}

