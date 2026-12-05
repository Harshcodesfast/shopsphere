
package com.ecommerce.product.config;

import java.security.NoSuchAlgorithmException;
import java.util.Base64;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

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
	JwtDecoder jwtDecoder(SecretKey secretKey) {

		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secretKey).macAlgorithm(MacAlgorithm.HS256).build();

		decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("user-service"));

		return decoder;
	}

}
