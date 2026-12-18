package com.abdalrahman.springcommerce.order.service;

import com.abdalrahman.springcommerce.cart.dtos.CartItemResponse;
import com.abdalrahman.springcommerce.cart.dtos.CartResponse;
import com.abdalrahman.springcommerce.cart.service.CartService;
import com.abdalrahman.springcommerce.order.Order;
import com.abdalrahman.springcommerce.order.OrderItem;
import com.abdalrahman.springcommerce.order.OrderStatus;
import com.abdalrahman.springcommerce.order.dtos.OrderResponse;
import com.abdalrahman.springcommerce.order.repository.OrderRepository;
import com.abdalrahman.springcommerce.product.dtos.ProductResponse;
import com.abdalrahman.springcommerce.product.service.ProductService;
import com.abdalrahman.springcommerce.shared.errors.exceptions.InsufficientStockException;
import com.abdalrahman.springcommerce.user.service.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class OrderServiceImplTest {
    @Mock
    private OrderRepository orderRepository;

    @Mock
    private CartService cartService;

    @Mock
    private ProductService productService;

    @Mock
    private UserService userService;

    @InjectMocks
    private OrderServiceImpl orderService;


    private static final Long USER_ID = 1L;

    @Test
    @DisplayName("Placing an order decreases stock and creates the order when the cart has items")
    public void placeOrder_decreaseStockAndCreateOrder_whenCartHasItems() {
        //Arrange
        CartItemResponse item = new CartItemResponse(
                1L, "Wireless Mouse", new BigDecimal("150.00"), 2, new BigDecimal("300.00")
        );

        CartResponse cart = new CartResponse(1L, 1L, List.of(item), new BigDecimal("300.00"));

        ProductResponse updatedProduct = new ProductResponse(
                1L, "SKU-MS-1", "Wireless Mouse", "Ergonomic", new BigDecimal("150.00"), 4, "Logitech"
        );

        when(cartService.getCart(USER_ID)).thenReturn(cart);
        when(productService.decreaseStock(1L, 2)).thenReturn(updatedProduct);
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        //Act
        OrderResponse orderResponse = orderService.placeOrder(USER_ID);

        //Assert
        ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(captor.capture());
        Order savedOrder = captor.getValue();

        assertThat(savedOrder.getUserId()).isEqualTo(USER_ID);
        assertThat(savedOrder.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(savedOrder.getTotalPrice()).isEqualByComparingTo("300.00");
        assertThat(orderResponse.items()).hasSize(1);

        verify(productService).decreaseStock(1L, 2);
        verify(cartService).clearCart(USER_ID);
    }

    @Test
    @DisplayName("Placing an order fails on insufficient stock and saves nothing when stock is short")
    public void placeOrder_throwsInsufficientStockAndSavesNothing_whenStockIsShort() {
        //Arrange
        List<CartItemResponse> items = List.of(
                new CartItemResponse(1L, "Wireless Mouse", new BigDecimal("150.00"), 1, new BigDecimal("150.00")),
                new CartItemResponse(2L, "Wired Mouse", new BigDecimal("100.00"), 3, new BigDecimal("300.00"))
        );

        CartResponse cart = new CartResponse(1L, 1L, items, new BigDecimal("450.00"));

        when(cartService.getCart(USER_ID)).thenReturn(cart);
        when(productService.decreaseStock(1L, 1)).thenThrow(new InsufficientStockException("Insufficient quantity!"));

        //Act And Assert
        assertThatThrownBy(() -> orderService.placeOrder(USER_ID))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessage("Insufficient quantity!");

        verify(productService, never()).decreaseStock(eq(2L), anyInt());
        verify(orderRepository, never()).save(any(Order.class));
        verify(cartService, never()).clearCart(USER_ID);
    }

    @Test
    @DisplayName("Cancelling an order restores the stock")
    public void updateStatus_restoresStock_whenOrderIsCancelled() {
        //Arrange
        Long orderId = 23L;

        Order order = new Order(USER_ID, OrderStatus.PENDING);
        order.addItem(new OrderItem(10L, "Mechanical Keyboard", 2, new BigDecimal("250.00")));
        order.addItem(new OrderItem(20L, "Wireless Mouse", 1, new BigDecimal("100.00")));
        order.changeStatus(OrderStatus.CONFIRMED);


        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        //Act
        OrderResponse orderResponse = orderService.updateStatus(orderId,OrderStatus.CANCELLED);

        //Assert
        assertThat(orderResponse.status()).isEqualTo(OrderStatus.CANCELLED);
        verify(productService).increaseStock(10L,2);
        verify(productService).increaseStock(20L,1);
        verify(orderRepository).save(any(Order.class));
    }
}
