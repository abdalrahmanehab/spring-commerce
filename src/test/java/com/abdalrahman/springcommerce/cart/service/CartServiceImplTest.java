package com.abdalrahman.springcommerce.cart.service;

import com.abdalrahman.springcommerce.cart.Cart;
import com.abdalrahman.springcommerce.cart.CartItem;
import com.abdalrahman.springcommerce.cart.dtos.AddToCartRequest;
import com.abdalrahman.springcommerce.cart.dtos.CartResponse;
import com.abdalrahman.springcommerce.cart.dtos.UpdateCartItemRequest;
import com.abdalrahman.springcommerce.cart.repository.CartRepository;
import com.abdalrahman.springcommerce.product.dtos.ProductResponse;
import com.abdalrahman.springcommerce.product.service.ProductService;
import com.abdalrahman.springcommerce.shared.errors.exceptions.InsufficientStockException;
import com.abdalrahman.springcommerce.shared.errors.exceptions.ResourceNotFoundException;
import com.abdalrahman.springcommerce.user.service.UserService;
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
class CartServiceImplTest {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private ProductService productService;

    @Mock
    private UserService userService;

    @InjectMocks
    private CartServiceImpl cartService;

    public static final long USER_ID = 1L;

    @Test
    @DisplayName("Merges Quantity When Product Already In Cart")
    public void addItem_mergesQuantity_whenProductAlreadyInCart() {
        //Arrange
        Cart cart = new Cart(USER_ID);
        CartItem item = new CartItem(10L, 2);
        cart.addItem(item);

        AddToCartRequest request = new AddToCartRequest(10L, 3);
        ProductResponse product = new ProductResponse(
                10L, "SKU-MS-1", "Wireless Mouse", "Ergonomic", new BigDecimal("100.00"), 12, "Logitech"
        );

        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
        when(productService.getById(10L)).thenReturn(product);

        //Act
        CartResponse cartResponse = cartService.addItem(USER_ID, request);

        //Assert
        assertThat(cartResponse.totalPrice()).isEqualByComparingTo("500.00");
        assertThat(cartResponse.items()).hasSize(1);
        assertThat(cartResponse.items().get(0).quantity()).isEqualTo(5);
    }

    @Test
    @DisplayName("Throws Insufficient Stock And Updates Nothing When Stock Is Short")
    public void addItem_throwsInsufficientStockAndUpdatesNothing_whenStockIsShort() {
        //Arrange
        Cart cart = new Cart(USER_ID);
        CartItem item = new CartItem(10L, 2);
        cart.addItem(item);

        AddToCartRequest request = new AddToCartRequest(10L, 5);
        ProductResponse product = new ProductResponse(
                10L, "SKU-MS-1", "Wireless Mouse", "Ergonomic", new BigDecimal("100.00"), 3, "Logitech"
        );

        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
        when(productService.getById(10L)).thenReturn(product);


        //Act and Assert
        assertThatThrownBy(() -> cartService.addItem(USER_ID, request))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessage("Insufficient stock for product with ID: 10");
        assertThat(item.getQuantity()).isEqualTo(2);
    }

    @Test
    @DisplayName("Updates Cart Item Quantity when Item Exists")
    public void updateItemQuantity_updatesQuantity_whenItemExists() {
        //Arrange
        Long productId = 10L;

        Cart cart = new Cart(USER_ID);
        CartItem item = new CartItem(10L, 2);
        cart.addItem(item);

        UpdateCartItemRequest request = new UpdateCartItemRequest(5);
        ProductResponse product = new ProductResponse(
                10L, "SKU-MS-1", "Wireless Mouse", "Ergonomic", new BigDecimal("100.00"), 12, "Logitech"
        );

        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
        when(productService.getById(10L)).thenReturn(product);

        //Act
        CartResponse cartResponse = cartService.updateItemQuantity(USER_ID, productId, request);

        //Assert
        assertThat(cartResponse.totalPrice()).isEqualByComparingTo("500.00");
        assertThat(cartResponse.items().get(0).quantity()).isEqualTo(5);
    }

    @Test
    @DisplayName("Throws Resource Not Found Exception When Product Not In Cart")
    public void updateItemQuantity_throwsResourceNotFound_whenProductNotInCart() {
        //Arrange
        Long productId = 11L;

        Cart cart = new Cart(USER_ID);
        CartItem item = new CartItem(10L, 2);
        cart.addItem(item);
        UpdateCartItemRequest request = new UpdateCartItemRequest(5);

        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));

        //Act and Assert
        assertThatThrownBy(() -> cartService.updateItemQuantity(USER_ID, productId, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Product with ID: 11 not found in cart");

        verify(productService, never()).getById(productId);
    }

    @Test
    @DisplayName("Remove Only Target Item When Cart Has Multiple Items")
    public void removeItem_removesOnlyTargetItem_whenCartHasMultipleItems() {
        //Arrange
        Long productId = 10L;

        Cart cart = new Cart(USER_ID);
        cart.addItem(new CartItem(10L, 2));
        cart.addItem(new CartItem(11L, 4));

        ProductResponse product = new ProductResponse(
                11L, "SKU-MS-1", "Wireless Mouse", "Ergonomic", new BigDecimal("100.00"), 13, "Logitech"
        );

        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
        when(productService.getById(11L)).thenReturn(product);

        //Act
        CartResponse cartResponse = cartService.removeItem(USER_ID, productId);

        //Assert
        assertThat(cartResponse.items()).hasSize(1);
        assertThat(cartResponse.items().get(0).productId()).isEqualTo(11L);
    }
}