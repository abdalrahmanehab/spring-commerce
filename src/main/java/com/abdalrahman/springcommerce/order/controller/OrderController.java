package com.abdalrahman.springcommerce.order.controller;

import com.abdalrahman.springcommerce.order.dtos.OrderResponse;
import com.abdalrahman.springcommerce.order.dtos.UpdateOrderRequest;
import com.abdalrahman.springcommerce.order.service.OrderService;
import com.abdalrahman.springcommerce.security.CurrentUser;
import com.abdalrahman.springcommerce.shared.errors.models.PageResponse;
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
public class OrderController {

    private final OrderService orderService;
    private final CurrentUser currentUser;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse placeOrder() {
        return orderService.placeOrder(currentUser.id());
    }

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    public PageResponse<OrderResponse> getMyOrders(
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return orderService.getByUserId(currentUser.id(), pageable);
    }

    @GetMapping("/{orderId}")
    @ResponseStatus(HttpStatus.OK)
    public OrderResponse getById(@PathVariable @Positive final Long orderId) {
        OrderResponse order = orderService.getById(orderId);
        currentUser.checkOwnerAndAdmin(order.userId());
        return order;
    }

    @GetMapping("/user/{userId}")
    @ResponseStatus(HttpStatus.OK)
    public PageResponse<OrderResponse> getByUserId(@PathVariable @Positive final Long userId
            , @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return orderService.getByUserId(userId, pageable);
    }

    @PatchMapping("/{orderId}/status")
    @ResponseStatus(HttpStatus.OK)
    public OrderResponse updateOrderStatus(
            @Valid @RequestBody final UpdateOrderRequest request,
            @PathVariable @Positive final Long orderId) {
        return orderService.updateStatus(orderId, request.getStatus());
    }

    @GetMapping("/all")
    @ResponseStatus(HttpStatus.OK)
    public PageResponse<OrderResponse> getAllOrders(
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return orderService.getAll(pageable);
    }
}