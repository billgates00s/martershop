package com.sportshop.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.sportshop.entity.ProductEntity;
import com.sportshop.repository.ProductRepository;
import com.sportshop.service.IProductService;

@Service
public class ProductService implements IProductService{
    @Autowired
    private ProductRepository productRepository;

    @Override
    public List<ProductEntity> getAllProduct() {
        return productRepository.findAll();
    }

    @Override
    public  ProductEntity getByID(Long id) {
        return productRepository.findById(id).orElse(null);
    }

    @Override
    public ProductEntity save(ProductEntity product) {
        return productRepository.save(product);
    }

    @Override
    public void increaseView(Long id) {
        productRepository.incrementViews(id);
    }

    @Override
    public List<ProductEntity> getHighViewLowSell() {
        return productRepository.findTop10ByOrderByViewsDesc();
    }
}
