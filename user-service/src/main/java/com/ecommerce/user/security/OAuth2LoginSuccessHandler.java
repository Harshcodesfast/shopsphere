package com.ecommerce.user.security;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import com.ecommerce.user.entity.User;
import com.ecommerce.user.entity.Role;
import com.ecommerce.user.repository.UserRepository;
import com.ecommerce.user.repository.RoleRepository;
import com.ecommerce.user.service.RefreshTokenService;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class OAuth2LoginSuccessHandler
        implements AuthenticationSuccessHandler {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication)
            throws IOException, ServletException {

    	OidcUser oidcUser =
    	        (OidcUser) authentication.getPrincipal();

    	Map<String, Object> attributes = oidcUser.getClaims();

        String email = (String) attributes.get("email");

        Boolean emailVerified =
                (Boolean) attributes.get("email_verified");

        if (email == null || !Boolean.TRUE.equals(emailVerified)) {
            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Google email is not verified"
            );
            return;
        }

        User user = userRepository.findByEmail(email)
                .orElseGet(() -> createUser(attributes, email));

        List<String> roles = user.getRoles()
                .stream()
                .map(Role::getName)
                .toList();

        String accessToken = jwtService.generateAccessToken(
                user.getId(),
                user.getEmail(),
                roles
        );

        String refreshToken =
                refreshTokenService.createRefreshToken(user);

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        response.getWriter().write("""
                {
                  "accessToken": "%s",
                  "refreshToken": "%s",
                  "tokenType": "Bearer",
                  "userId": %d,
                  "email": "%s"
                }
                """.formatted(
                    accessToken,
                    refreshToken,
                    user.getId(),
                    user.getEmail()
                ));
    }

    private User createUser(
            Map<String, Object> attributes,
            String email) {

        Role userRole = roleRepository.findByName("ROLE_USER")
                .orElseThrow(() ->
                        new IllegalStateException("ROLE_USER not found"));

        User user = User.builder()
                .email(email)
                .firstName((String) attributes.get("given_name"))
                .lastName((String) attributes.get("family_name"))
                .roles(Set.of(userRole))
                .build();

        return userRepository.save(user);
    }
}