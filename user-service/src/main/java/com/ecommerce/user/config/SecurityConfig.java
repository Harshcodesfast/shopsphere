
package com.ecommerce.user.config;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import com.ecommerce.user.security.JwtRoleConverter;
import com.ecommerce.user.security.OAuth2LoginSuccessHandler;

import jakarta.annotation.PostConstruct;

import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

	private final JwtRoleConverter jwtRoleConverter;
	private final OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler;
	
	 @Value("${jwt.secret}")
	    private String jwtSecret;

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

		http.csrf(csrf -> csrf.disable())

				.sessionManagement(session ->
			    session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
						)

				.authorizeHttpRequests(auth -> auth
					    .requestMatchers(
					        "/api/auth/register",
					        "/api/auth/login",
					        "/api/auth/refresh",
					        "/api/auth/logout",
					        "/oauth2/**",
					        "/login/**"
					    ).permitAll()
					    .anyRequest().authenticated()
					)
				.oauth2Login(oauth2 -> oauth2
					    .successHandler(oAuth2LoginSuccessHandler)
					)
				.oauth2ResourceServer(
						oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));

		return http.build();
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {

		return configuration.getAuthenticationManager();
	}

	@Bean
	JwtAuthenticationConverter jwtAuthenticationConverter() {

		JwtAuthenticationConverter converter = new JwtAuthenticationConverter();

		converter.setJwtGrantedAuthoritiesConverter(jwtRoleConverter);

		return converter;
	}
	

}
