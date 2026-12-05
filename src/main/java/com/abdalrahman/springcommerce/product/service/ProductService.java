package com.abdalrahman.springcommerce.product.service;

import com.abdalrahman.springcommerce.product.dtos.ProductRequest;
import com.abdalrahman.springcommerce.product.dtos.ProductResponse;
import com.abdalrahman.springcommerce.shared.errors.exceptions.DuplicateSkuException;
import com.abdalrahman.springcommerce.shared.errors.exceptions.InsufficientStockException;
import com.abdalrahman.springcommerce.shared.errors.exceptions.ResourceNotFoundException;
import com.abdalrahman.springcommerce.shared.errors.models.PageResponse;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;

public interface ProductService {

    ProductResponse create(ProductRequest request) throws DuplicateSkuException;

    ProductResponse getById(Long id) throws ResourceNotFoundException;

    ProductResponse getBySku(String sku) throws ResourceNotFoundException;

    PageResponse<ProductResponse> getAll(
            String brand,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Pageable pageable
    );

    ProductResponse update(Long id, ProductRequest request) throws ResourceNotFoundException, DuplicateSkuException;

    void delete(Long id) throws ResourceNotFoundException;

    void deleteAll();

    ProductResponse decreaseStock(Long productId, int quantity) throws ResourceNotFoundException, InsufficientStockException;

    void increaseStock(Long productId, int quantity) throws ResourceNotFoundException;
}