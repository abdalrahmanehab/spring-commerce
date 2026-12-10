package com.abdalrahman.springcommerce.order.controller;

import com.abdalrahman.springcommerce.order.dtos.OrderResponse;
import com.abdalrahman.springcommerce.order.dtos.UpdateOrderRequest;
import com.abdalrahman.springcommerce.order.service.OrderService;
import com.abdalrahman.springcommerce.security.CurrentUser;
import com.abdalrahman.springcommerce.shared.errors.models.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@Validated
@Tag(name = "Orders", description = "Checkout, order history, and status management")
public class OrderController {

    private final OrderService orderService;
    private final CurrentUser currentUser;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Checkout current cart and place a new order")
    public OrderResponse placeOrder() {
        return orderService.placeOrder(currentUser.id());
    }

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get current user's order history")
    public PageResponse<OrderResponse> getMyOrders(
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return orderService.getByUserId(currentUser.id(), pageable);
    }

    @GetMapping("/{orderId}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get order details by ID (Owner or Admin)")
    public OrderResponse getById(@PathVariable @Positive final Long orderId) {
        OrderResponse order = orderService.getById(orderId);
        currentUser.checkOwnerAndAdmin(order.userId());
        return order;
    }

    @GetMapping("/user/{userId}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get orders for a specific user (Admin only)")
    public PageResponse<OrderResponse> getByUserId(@PathVariable @Positive final Long userId
            , @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return orderService.getByUserId(userId, pageable);
    }

    @PatchMapping("/{orderId}/status")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Update order status or cancel order (Admin only)")
    public OrderResponse updateOrderStatus(
            @Valid @RequestBody final UpdateOrderRequest request,
            @PathVariable @Positive final Long orderId) {
        return orderService.updateStatus(orderId, request.getStatus());
    }

    @GetMapping("/all")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get all orders across all users (Admin only)")
    public PageResponse<OrderResponse> getAllOrders(
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return orderService.getAll(pageable);
    }
}