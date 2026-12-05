package com.ecommerce.user.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;


@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class UserIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void shouldCreateUserInDatabase() throws Exception {

        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "firstName": "Harsh",
                            "lastName": "Developer",
                            "email": "integration@example.com",
                            "phone": "9876543210"
                        }
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.firstName").value("Harsh"))
                .andExpect(jsonPath("$.email")
                        .value("integration@example.com"));
    }
    @Test
    void shouldRejectDuplicateEmail() throws Exception {

        String requestBody = """
                {
                    "firstName": "Harsh",
                    "lastName": "Developer",
                    "email": "duplicate@example.com",
                    "phone": "9876543210"
                }
                """;

        // First request: Create user
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isCreated());

        // Second request: Same email
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isConflict());
    }	
    @Test
    void shouldRetrieveUserFromDatabase() throws Exception {

        String requestBody = """
                {
                    "firstName": "Harsh",
                    "lastName": "Developer",
                    "email": "retrieve@example.com",
                    "phone": "9876543210"
                }
                """;

        // Create user
        String response = mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // Extract generated ID from response
        long userId = objectMapper
                .readTree(response)
                .get("id")
                .asLong();

        // Retrieve user from database through GET endpoint
        mockMvc.perform(get("/api/users/" + userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId))
                .andExpect(jsonPath("$.email")
                        .value("retrieve@example.com"));
    }
    @Test
    void shouldUpdateUserInDatabase() throws Exception {

        // Create user first
        String createRequest = """
                {
                    "firstName": "Harsh",
                    "lastName": "Developer",
                    "email": "before@example.com",
                    "phone": "9876543210"
                }
                """;

        String response = mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(createRequest))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        long userId = objectMapper.readTree(response)
                .get("id").asLong();

        // Update user
        String updateRequest = """
                {
                    "firstName": "Harsh Kumar",
                    "lastName": "Developer",
                    "email": "after@example.com",
                    "phone": "9999999999"
                }
                """;

        mockMvc.perform(put("/api/users/" + userId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateRequest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Harsh Kumar"))
                .andExpect(jsonPath("$.email").value("after@example.com"));

        // Verify persisted update through GET
        mockMvc.perform(get("/api/users/" + userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("after@example.com"));
    }
    @Test
    void shouldDeleteUserFromDatabase() throws Exception {

        // Arrange: Create user
        String requestBody = """
                {
                    "firstName": "Harsh",
                    "lastName": "Developer",
                    "email": "delete@example.com",
                    "phone": "9876543210"
                }
                """;

        String response = mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        long userId = objectMapper.readTree(response)
                .get("id").asLong();

        // Act: Delete user
        mockMvc.perform(delete("/api/users/" + userId))
                .andExpect(status().isNoContent());

        // Assert: Verify user no longer exists
        mockMvc.perform(get("/api/users/" + userId))
                .andExpect(status().isNotFound());
    }
}