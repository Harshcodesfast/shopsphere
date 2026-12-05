package com.ecommerce.user.service;



import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.ecommerce.user.dto.CreateUserRequest;
import com.ecommerce.user.dto.UpdateUserRequest;
import com.ecommerce.user.dto.UserResponse;

public interface UserService {

	UserResponse createUser(CreateUserRequest request);

	Page<UserResponse> getAllUsers(Pageable pageable);

    void deleteUser(Long id);

    UserResponse getUserById(Long id);

    UserResponse updateUser(Long id, UpdateUserRequest request);

    UserResponse getCurrentUser(String email);
    
}