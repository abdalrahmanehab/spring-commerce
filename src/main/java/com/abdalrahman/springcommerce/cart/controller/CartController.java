package com.abdalrahman.springcommerce.cart.controller;

import com.abdalrahman.springcommerce.cart.dtos.AddToCartRequest;
import com.abdalrahman.springcommerce.cart.dtos.CartResponse;
import com.abdalrahman.springcommerce.cart.dtos.UpdateCartItemRequest;
import com.abdalrahman.springcommerce.cart.service.CartService;
import com.abdalrahman.springcommerce.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@RestController
@RequestMapping("/api/v1/carts")
@RequiredArgsConstructor
@Tag(name = "Shopping Cart", description = "Manage items in the authenticated user's cart")
public class CartController {

    private final CartService cartService;
    private final CurrentUser currentUser;

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get current user's cart and calculated totals")
    public CartResponse getCart() {
        return cartService.getCart(currentUser.id());
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Add item to cart or increment quantity")
    public CartResponse addItem(@Valid @RequestBody AddToCartRequest request) {
        return cartService.addItem(currentUser.id(), request);
    }

    @PutMapping("/items/{productId}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Update item quantity in cart")
    public CartResponse updateItemQuantity(
            @PathVariable Long productId,
            @Valid @RequestBody UpdateCartItemRequest request) {
        return cartService.updateItemQuantity(currentUser.id(), productId, request);
    }

    @DeleteMapping("/items/{productId}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Remove a specific item from cart")
    public CartResponse removeItem(@PathVariable Long productId) {
        return cartService.removeItem(currentUser.id(), productId);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove all items from cart")
    public void clearCart() {
        cartService.clearCart(currentUser.id());
    }

}
