
package com.ecommerce.user.config;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import java.security.NoSuchAlgorithmException;
import java.util.Base64;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

@Configuration
public class JwtConfig {

	@Bean
	SecretKey jwtSecretKey(@Value("${jwt.secret}") String secret) throws NoSuchAlgorithmException {
		byte[] decodedKey = Base64.getDecoder().decode(secret);
		System.out.println(
			    "JWT key fingerprint: " +
			    java.util.HexFormat.of().formatHex(
			        java.security.MessageDigest
			            .getInstance("SHA-256")
			            .digest(decodedKey)
			    )
			);
		if (decodedKey.length < 32) {
			throw new IllegalArgumentException("JWT secret must be at least 32 bytes");
		}
		return new SecretKeySpec(decodedKey, "HmacSHA256");
	}
	

	@Bean
	JwtEncoder jwtEncoder(SecretKey secretKey) {
		return new NimbusJwtEncoder(new ImmutableSecret<>(secretKey));
	}

	@Bean
	JwtDecoder jwtDecoder(SecretKey secretKey) {
		return NimbusJwtDecoder.withSecretKey(secretKey).macAlgorithm(MacAlgorithm.HS256).build();
	}
}
