package com.abdalrahman.springcommerce.product.service;

import com.abdalrahman.springcommerce.product.Product;
import com.abdalrahman.springcommerce.product.dtos.ProductRequest;
import com.abdalrahman.springcommerce.product.dtos.ProductResponse;
import com.abdalrahman.springcommerce.product.repository.ProductRepository;
import com.abdalrahman.springcommerce.shared.errors.exceptions.DuplicateSkuException;
import com.abdalrahman.springcommerce.shared.errors.exceptions.InsufficientStockException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductServiceImpl productService;

    @Test
    @DisplayName("Create fails when SKU exists")
    public void create_throwsDuplicateSku_whenSkuAlreadyExists() {
        //Arrange
        ProductRequest request = new ProductRequest(
                "SKU-MS-1", "Wireless Mouse", "Ergonomic", new BigDecimal("100.00"), 10, "Logitech"
        );

        Product product = Product.builder()
                .id(1L)
                .sku("SKU-MS-1")
                .build();

        when(productRepository.findBySku("SKU-MS-1")).thenReturn(Optional.of(product));

        //Act and Assert
        assertThatThrownBy(() -> productService.create(request))
                .isInstanceOf(DuplicateSkuException.class)
                .hasMessage("Product Already found!");
    }

    @Test
    @DisplayName("Update fails when SKU belongs to another product")
    public void update_throwsDuplicateSku_whenNewSkuBelongsToAnotherProduct() {
        //Arrange
        Long productId = 1L;
        ProductRequest request = new ProductRequest(
                "SKU-MS-1", "Mouse", "Ergonomic", new BigDecimal("300.00"), 9, "Logitech"
        );

        Product productToUpdate = Product.builder()
                .id(1L)
                .sku("SKU-MS")
                .build();

        Product product = Product.builder()
                .id(2L)
                .sku("SKU-MS-1")
                .build();

        when(productRepository.findById(1L)).thenReturn(Optional.of(productToUpdate));
        when(productRepository.findBySku(request.getSku())).thenReturn(Optional.of(product));

        //Act and Assert
        assertThatThrownBy(() -> productService.update(productId, request))
                .isInstanceOf(DuplicateSkuException.class)
                .hasMessage("SKU already taken");

        verify(productRepository, never()).save(productToUpdate);

    }

    @Test
    @DisplayName("Decrease stock when quantity is enough")
    public void decreaseStock_decreasesQuantity_whenStockIsSufficient() {
        Long productId = 1L;
        int quantity = 4;

        Product product = Product.builder()
                .id(1L)
                .quantity(12)
                .build();

        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(productRepository.save(product)).thenReturn(product);

        //Act
        ProductResponse productResponse = productService.decreaseStock(productId, quantity);

        //Assert
        assertThat(productResponse.quantity()).isEqualTo(8);
    }

    @Test
    @DisplayName("Decrease stock fails when quantity is short")
    public void decreaseStock_throwsInsufficientStock_whenStockIsShort() {
        //Arrange
        Long productId = 1L;
        int quantity = 4;

        Product product = Product.builder()
                .id(1L)
                .quantity(2)
                .build();

        when(productRepository.findById(productId)).thenReturn(Optional.of(product));

        //Act and Assert
        assertThatThrownBy(() -> productService.decreaseStock(productId, quantity))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessage("Insufficient amount of the Product in Stock!");
        assertThat(product.getQuantity()).isEqualTo(2L);

        verify(productRepository, never()).save(product);
    }

    @Test
    @DisplayName("Increase stock restores quantity")
    public void increaseStock_increasesQuantity_whenStockIsRestored() {
        //Arrange
        Long productId = 1L;
        int quantity = 4;

        Product product = Product.builder()
                .id(1L)
                .quantity(2)
                .build();

        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(productRepository.save(product)).thenReturn(product);

        //Act
        productService.increaseStock(productId, quantity);

        //Assert
        assertThat(product.getQuantity()).isEqualTo(6);
        verify(productRepository,times(1)).save(product);
    }

}