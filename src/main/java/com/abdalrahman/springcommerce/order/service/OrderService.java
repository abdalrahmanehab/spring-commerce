package com.abdalrahman.springcommerce.order.service;

import com.abdalrahman.springcommerce.order.OrderStatus;
import com.abdalrahman.springcommerce.order.dtos.OrderResponse;
import com.abdalrahman.springcommerce.shared.errors.exceptions.EmptyCartException;
import com.abdalrahman.springcommerce.shared.errors.exceptions.InsufficientStockException;
import com.abdalrahman.springcommerce.shared.errors.exceptions.InvalidOrderStateException;
import com.abdalrahman.springcommerce.shared.errors.exceptions.ResourceNotFoundException;
import com.abdalrahman.springcommerce.shared.errors.models.PageResponse;
import org.springframework.data.domain.Pageable;

public interface OrderService {

    OrderResponse placeOrder(Long userId)
            throws ResourceNotFoundException, EmptyCartException, InsufficientStockException;

    OrderResponse getById(Long orderId) throws ResourceNotFoundException;

    PageResponse<OrderResponse> getByUserId(Long userId, Pageable pageable)
            throws ResourceNotFoundException;

    PageResponse<OrderResponse> getAll(Pageable pageable);

    OrderResponse updateStatus(Long orderId, OrderStatus newStatus)
            throws ResourceNotFoundException, InvalidOrderStateException;
}