package com.ecommerce.user.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.ecommerce.user.entity.Role;
import com.ecommerce.user.repository.RoleRepository;

@Configuration
public class RoleInitializer {

    @Bean
    CommandLineRunner initializeRoles(RoleRepository roleRepository) {

        return args -> {
            createRoleIfNotExists(roleRepository, "ROLE_USER");
            createRoleIfNotExists(roleRepository, "ROLE_ADMIN");
            createRoleIfNotExists(roleRepository, "ROLE_SUPPORT");
        };
    }

    private void createRoleIfNotExists(
            RoleRepository repository, String roleName) {

        if (repository.findByName(roleName).isEmpty()) {
            Role role = new Role();
            role.setName(roleName);
            repository.save(role);
        }
    }
}