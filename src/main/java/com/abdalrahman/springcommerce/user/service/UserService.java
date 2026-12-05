package com.abdalrahman.springcommerce.user.service;

import com.abdalrahman.springcommerce.shared.errors.models.PageResponse;
import com.abdalrahman.springcommerce.user.dtos.RegisterRequest;
import com.abdalrahman.springcommerce.user.dtos.UserResponse;
import org.springframework.data.domain.Pageable;

public interface UserService {

    UserResponse register(RegisterRequest request);

    UserResponse getById(Long id);

    UserResponse getByEmail(String email);

    PageResponse<UserResponse> getAll(Pageable pageable);

    void delete(Long id);

}
