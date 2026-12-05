package com.abdalrahman.springcommerce.product.service;

import com.abdalrahman.springcommerce.product.Product;
import com.abdalrahman.springcommerce.product.QProduct;
import com.abdalrahman.springcommerce.product.dtos.ProductRequest;
import com.abdalrahman.springcommerce.product.dtos.ProductResponse;
import com.abdalrahman.springcommerce.product.repository.ProductRepository;
import com.abdalrahman.springcommerce.shared.errors.exceptions.DuplicateSkuException;
import com.abdalrahman.springcommerce.shared.errors.exceptions.InsufficientStockException;
import com.abdalrahman.springcommerce.shared.errors.exceptions.ResourceNotFoundException;
import com.abdalrahman.springcommerce.shared.errors.models.PageResponse;
import com.abdalrahman.springcommerce.shared.utils.SortValidator;
import com.abdalrahman.springcommerce.shared.utils.mapper.ProductMapper;
import com.querydsl.core.BooleanBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("id", "price", "name", "createdAt");

    private final ProductRepository productRepository;

    @Override
    public ProductResponse create(final ProductRequest productRequest) throws DuplicateSkuException {

        productRepository.findBySku(productRequest.getSku())
                .ifPresent(p -> {
                    log.warn("Duplicate SKU detected [sku={}]", productRequest.getSku());
                    throw new DuplicateSkuException("Product Already found!");
                });

        Product product = ProductMapper.toProduct(productRequest);
        ProductResponse response = ProductMapper.toProductResponse(productRepository.save(product));

        log.info("Product created [id={}, sku={}]", response.id(), response.sku());
        return response;
    }

    @Override
    public ProductResponse getById(final Long id) throws ResourceNotFoundException {
        return productRepository.findById(id)
                .map(ProductMapper::toProductResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + id));
    }

    @Override
    public ProductResponse getBySku(final String sku) throws ResourceNotFoundException {
        return productRepository.findBySku(sku)
                .map(ProductMapper::toProductResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with SKU: " + sku));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> getAll(
            String brand,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Pageable pageable
    ) {
        SortValidator.validate(pageable, ALLOWED_SORT_FIELDS);

        QProduct product = QProduct.product;
        BooleanBuilder booleanBuilder = new BooleanBuilder();

        if (brand != null && !brand.isBlank()) {
            booleanBuilder.and(product.brand.equalsIgnoreCase(brand));
        }
        if (minPrice != null) {
            booleanBuilder.and(product.price.goe(minPrice));
        }
        if (maxPrice != null) {
            booleanBuilder.and(product.price.loe(maxPrice));
        }

        Page<ProductResponse> page = productRepository.findAll(booleanBuilder, pageable)
                .map(ProductMapper::toProductResponse);

        return PageResponse.from(page);
    }

    @Override
    @Transactional
    public ProductResponse update(
            final Long id,
            final ProductRequest request)
            throws ResourceNotFoundException, DuplicateSkuException {

        Product productToUpdate = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + id));

        productRepository.findBySku(request.getSku())
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(p -> {
                    throw new DuplicateSkuException("SKU already taken");
                });

        productToUpdate.setName(request.getName());
        productToUpdate.setDescription(request.getDescription());
        productToUpdate.setPrice(request.getPrice());
        productToUpdate.setQuantity(request.getQuantity());
        productToUpdate.setBrand(request.getBrand());
        productToUpdate.setSku(request.getSku());

        Product updatedProduct = productRepository.save(productToUpdate);

        ProductResponse response = ProductMapper.toProductResponse(updatedProduct);

        log.info("Product updated [id={}, sku={}]", response.id(), response.sku());
        return response;
    }

    @Override
    public void delete(final Long id) throws ResourceNotFoundException {
        productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + id));

        productRepository.deleteById(id);
        log.info("Product deleted [id={}]", id);
    }

    @Override
    public void deleteAll() {
        log.warn("Deleting ALL products");
        productRepository.deleteAll();
    }

    @Override
    @Transactional
    public ProductResponse decreaseStock(Long productId, int quantity)
            throws ResourceNotFoundException, InsufficientStockException {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> {
                    log.warn("Product not found [id={}]", productId);
                    return new ResourceNotFoundException("Product not found with ID: " + productId);
                });

        if (quantity > product.getQuantity()) {
            log.warn("Insufficient stock [productId={}, available={}, requested={}]",
                    productId, product.getQuantity(), quantity);
            throw new InsufficientStockException("Insufficient amount of the Product in Stock!");
        }

        product.setQuantity(product.getQuantity() - quantity);
        Product updatedProduct = productRepository.save(product);

        log.info("Product stock decreased [id={}, remainingQuantity={}]",
                updatedProduct.getId(), updatedProduct.getQuantity());
        return ProductMapper.toProductResponse(updatedProduct);
    }

    @Override
    @Transactional
    public void increaseStock(final Long productId, final int quantity)
            throws ResourceNotFoundException {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> {
                    log.warn("Product not found [id={}]", productId);
                    return new ResourceNotFoundException("Product not found with ID: " + productId);
                });

        product.setQuantity(product.getQuantity() + quantity);
        Product updatedProduct = productRepository.save(product);

        log.info("Product stock increased [id={}, newQuantity={}]",
                updatedProduct.getId(), updatedProduct.getQuantity());
    }

}
