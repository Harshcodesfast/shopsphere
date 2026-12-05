package com.ecommerce.user.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import org.springframework.http.MediaType;
import com.ecommerce.user.exception.ResourceNotFoundException;
import com.ecommerce.user.exception.EmailAlreadyExistsException;
import com.ecommerce.user.dto.CreateUserRequest;
import com.ecommerce.user.dto.UserResponse;

import com.ecommerce.user.service.UserService;

@WebMvcTest(UserController.class)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;
    
    @Test
    void shouldCreateUserSuccessfully() throws Exception {

        // Arrange
        UserResponse response = UserResponse.builder()
                .id(1L)
                .firstName("Harsh")
                .lastName("Developer")
                .email("harsh@example.com")
                .phone("9876543210")
                .build();

        when(userService.createUser(any(CreateUserRequest.class)))
                .thenReturn(response);

        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "firstName": "Harsh",
                            "lastName": "Developer",
                            "email": "harsh@example.com",
                            "phone": "9876543210"
                        }
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.firstName").value("Harsh"))
                .andExpect(jsonPath("$.email").value("harsh@example.com"));
    }
    @Test
    void shouldRejectInvalidEmail() throws Exception {

        // Act & Assert
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "firstName": "Harsh",
                            "lastName": "Developer",
                            "email": "invalid-email",
                            "phone": "9876543210"
                        }
                        """))
                .andExpect(status().isBadRequest());

        // Service must never be called
        verify(userService, never())
                .createUser(any(CreateUserRequest.class));
    }
    @Test
    void shouldRejectMissingFirstName() throws Exception {

        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "firstName": "",
                            "lastName": "Developer",
                            "email": "harsh@example.com",
                            "phone": "9876543210"
                        }
                        """))
                .andExpect(status().isBadRequest());

        verify(userService, never())
                .createUser(any(CreateUserRequest.class));
    }
    @Test
    void shouldReturnConflictWhenEmailAlreadyExists() throws Exception {

        // Arrange
        when(userService.createUser(any(CreateUserRequest.class)))
                .thenThrow(new EmailAlreadyExistsException(
                        "Email already exists"
                ));

        // Act & Assert
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "firstName": "Harsh",
                            "lastName": "Developer",
                            "email": "harsh@example.com",
                            "phone": "9876543210"
                        }
                        """))
                .andExpect(status().isConflict());
    }
    @Test
    void shouldGetUserByIdSuccessfully() throws Exception {

        UserResponse response = UserResponse.builder()
                .id(1L)
                .firstName("Harsh")
                .lastName("Developer")
                .email("harsh@example.com")
                .phone("9876543210")
                .build();

        when(userService.getUserById(1L))
                .thenReturn(response);

        mockMvc.perform(get("/api/users/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.firstName").value("Harsh"))
                .andExpect(jsonPath("$.email").value("harsh@example.com"));
    }
    @Test
    void shouldReturn404WhenUserDoesNotExist() throws Exception {

        when(userService.getUserById(99L))
                .thenThrow(new ResourceNotFoundException("User not found"));

        mockMvc.perform(get("/api/users/99"))
                .andExpect(status().isNotFound());
    }
    @Test
    void shouldReturnPaginatedUsers() throws Exception {

        // Arrange
        UserResponse user1 = UserResponse.builder()
                .id(1L)
                .firstName("Harsh")
                .lastName("Developer")
                .email("harsh@example.com")
                .phone("9876543210")
                .build();

        UserResponse user2 = UserResponse.builder()
                .id(2L)
                .firstName("John")
                .lastName("Developer")
                .email("john@example.com")
                .phone("9876543211")
                .build();

        Pageable pageable = PageRequest.of(0, 2);

        Page<UserResponse> page = new PageImpl<>(
                List.of(user1, user2),
                pageable,
                10
        );

        when(userService.getAllUsers(any(Pageable.class)))
                .thenReturn(page);
        
        mockMvc.perform(get("/api/users")
                .param("page", "0")
                .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(10))
                .andExpect(jsonPath("$.totalPages").value(5))
                .andExpect(jsonPath("$.content[0].firstName").value("Harsh"));
    }
    @Test
    void shouldDeleteUserSuccessfully() throws Exception {

        // Act & Assert
        mockMvc.perform(delete("/api/users/1"))
                .andExpect(status().isNoContent());

        // Verify service method was called
        verify(userService).deleteUser(1L);
    }
    @Test
    void shouldReturn404WhenDeletingNonExistingUser() throws Exception {

        // Arrange
        doThrow(new ResourceNotFoundException("User not found"))
                .when(userService).deleteUser(99L);

        // Act & Assert
        mockMvc.perform(delete("/api/users/99"))
                .andExpect(status().isNotFound());

        verify(userService).deleteUser(99L);
    }

}