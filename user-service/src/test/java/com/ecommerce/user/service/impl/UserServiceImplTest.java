package com.ecommerce.user.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.mockito.ArgumentMatchers.any;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.ecommerce.user.dto.CreateUserRequest;
import com.ecommerce.user.dto.UpdateUserRequest;
import com.ecommerce.user.dto.UserResponse;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.exception.EmailAlreadyExistsException;
import com.ecommerce.user.exception.ResourceNotFoundException;
import com.ecommerce.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserServiceImpl userService;

    @Test
    void shouldCreateUserSuccessfully() {

        // Arrange: Prepare input
        CreateUserRequest request = new CreateUserRequest();

        request.setFirstName("Harsh");
        request.setLastName("Developer");
        request.setEmail("harsh@example.com");
        request.setPhone("9876543210");

        // Mock repository behaviour
        when(userRepository.existsByEmail(request.getEmail()))
                .thenReturn(false);

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> {
                    User user = invocation.getArgument(0);
                    user.setId(1L);
                    return user;
                });

        // Act: Execute service method
        UserResponse response = userService.createUser(request);

        // Assert: Verify result
        assertNotNull(response);
        assertEquals(1L, response.getId());
        assertEquals("Harsh", response.getFirstName());
        assertEquals("harsh@example.com", response.getEmail());

        // Verify repository interactions
        verify(userRepository).existsByEmail("harsh@example.com");
        verify(userRepository).save(any(User.class));
    }
    
    @Test
    void shouldThrowExceptionWhenEmailAlreadyExists() {

        // Arrange
        CreateUserRequest request = new CreateUserRequest();

        request.setFirstName("Harsh");
        request.setLastName("Developer");
        request.setEmail("harsh@example.com");
        request.setPhone("9876543210");

        when(userRepository.existsByEmail(request.getEmail()))
                .thenReturn(true);

        // Act & Assert
        assertThrows(
                EmailAlreadyExistsException.class,
                () -> userService.createUser(request)
        );

        // Verify save was never called
        verify(userRepository, never()).save(any(User.class));
    }
    @Test
    void shouldGetUserByIdSuccessfully() {

        // Arrange
        User user = User.builder()
                .id(1L)
                .firstName("Harsh")
                .lastName("Developer")
                .email("harsh@example.com")
                .phone("9876543210")
                .build();

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        // Act
        UserResponse response = userService.getUserById(1L);

        // Assert
        assertNotNull(response);
        assertEquals(1L, response.getId());
        assertEquals("Harsh", response.getFirstName());
        assertEquals("harsh@example.com", response.getEmail());

        verify(userRepository).findById(1L);
    }
    @Test
    void shouldThrowExceptionWhenUserDoesNotExist() {

        // Arrange
        when(userRepository.findById(99L))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                ResourceNotFoundException.class,
                () -> userService.getUserById(99L)
        );

        verify(userRepository).findById(99L);
    }
    
    @Test
    void shouldUpdateUserSuccessfully() {

        // Arrange
        User existingUser = User.builder()
                .id(1L)
                .firstName("Harsh")
                .lastName("Developer")
                .email("old@example.com")
                .phone("9876543210")
                .build();

        UpdateUserRequest request = new UpdateUserRequest();
        request.setFirstName("Harsh Kumar");
        request.setLastName("Developer");
        request.setEmail("new@example.com");
        request.setPhone("9999999999");

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(existingUser));

        when(userRepository.existsByEmail("new@example.com"))
                .thenReturn(false);

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        UserResponse response = userService.updateUser(1L, request);

        // Assert
        assertNotNull(response);
        assertEquals("Harsh Kumar", response.getFirstName());
        assertEquals("new@example.com", response.getEmail());
        assertEquals("9999999999", response.getPhone());

        verify(userRepository).findById(1L);
        verify(userRepository).save(any(User.class));
    }
    @Test
    void shouldThrowExceptionWhenUpdatingWithExistingEmail() {

        // Arrange
        User existingUser = User.builder()
                .id(1L)
                .firstName("Harsh")
                .lastName("Developer")
                .email("old@example.com")
                .phone("9876543210")
                .build();

        UpdateUserRequest request = new UpdateUserRequest();
        request.setFirstName("Harsh");
        request.setLastName("Developer");
        request.setEmail("taken@example.com");
        request.setPhone("9876543210");

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(existingUser));

        when(userRepository.existsByEmail("taken@example.com"))
                .thenReturn(true);

        // Act & Assert
        assertThrows(
                EmailAlreadyExistsException.class,
                () -> userService.updateUser(1L, request)
        );

        verify(userRepository, never()).save(any(User.class));
    }
    @Test
    void shouldDeleteUserSuccessfully() {

        // Arrange
        when(userRepository.existsById(1L))
                .thenReturn(true);

        // Act
        userService.deleteUser(1L);

        // Assert
        verify(userRepository).existsById(1L);
        verify(userRepository).deleteById(1L);
    }
    @Test
    void shouldThrowExceptionWhenDeletingNonExistingUser() {

        // Arrange
        when(userRepository.existsById(99L))
                .thenReturn(false);

        // Act & Assert
        assertThrows(
                ResourceNotFoundException.class,
                () -> userService.deleteUser(99L)
        );

        // Ensure delete was never executed
        verify(userRepository, never()).deleteById(99L);
    }
    @Test
    void shouldReturnPaginatedUsers() {

        // Arrange
        User user1 = User.builder()
                .id(1L)
                .firstName("Harsh")
                .lastName("Developer")
                .email("harsh@example.com")
                .phone("9876543210")
                .build();

        User user2 = User.builder()
                .id(2L)
                .firstName("John")
                .lastName("Developer")
                .email("john@example.com")
                .phone("9876543211")
                .build();

        Pageable pageable = PageRequest.of(0, 2);

        Page<User> userPage = new PageImpl<>(
                List.of(user1, user2),
                pageable,
                10
        );

        when(userRepository.findAll(pageable))
                .thenReturn(userPage);

        // Act
        Page<UserResponse> response = userService.getAllUsers(pageable);

        // Assert
        assertEquals(2, response.getContent().size());
        assertEquals(10, response.getTotalElements());
        assertEquals(5, response.getTotalPages());

        assertEquals("Harsh", response.getContent().get(0).getFirstName());
        assertEquals("John", response.getContent().get(1).getFirstName());

        verify(userRepository).findAll(pageable);
    }
    
}