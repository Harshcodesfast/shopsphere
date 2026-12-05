
package com.ecommerce.product.security;

import com.ecommerce.product.config.JwtConfig;
import com.ecommerce.product.config.SecurityConfig;
import com.ecommerce.product.controller.ProductController;
import com.ecommerce.product.service.ProductService;
import com.ecommerce.product.dto.ProductRequest;
import com.ecommerce.product.dto.ProductResponse;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.jwt.JwsHeader;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = ProductController.class, properties = "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@Import({ SecurityConfig.class, JwtConfig.class })
class ProductSecurityTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private ProductService productService;

	private static final String SECRET = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

	private String generateToken(String role, Instant expiry, String issuer) {

		byte[] decoded = Base64.getDecoder().decode(SECRET);

		SecretKey key = new SecretKeySpec(decoded, "HmacSHA256");

		JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));

		Instant now = Instant.now();

		JwtClaimsSet claims = JwtClaimsSet.builder().issuer(issuer).subject("1").issuedAt(now.minusSeconds(600))
				.expiresAt(expiry).claim("email", "test@example.com").claim("roles", List.of(role)).build();

		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

		return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
	}

	private String validToken(String role) {
		return generateToken(role, Instant.now().plusSeconds(600), "user-service");
	}

	@Test
	void requestWithoutToken_shouldReturn401() throws Exception {

		mockMvc.perform(get("/api/products/1")).andExpect(status().isUnauthorized());
	}

	@Test
	void requestWithInvalidToken_shouldReturn401() throws Exception {

		mockMvc.perform(get("/api/products/1").header("Authorization", "Bearer invalid.token.value"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void requestWithExpiredToken_shouldReturn401() throws Exception {

		String token = generateToken("ROLE_USER", Instant.now().minusSeconds(120), "user-service");

		mockMvc.perform(get("/api/products/1").header("Authorization", "Bearer " + token))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void requestWithWrongIssuer_shouldReturn401() throws Exception {

		String token = generateToken("ROLE_USER", Instant.now().plusSeconds(600), "wrong-issuer");

		mockMvc.perform(get("/api/products/1").header("Authorization", "Bearer " + token))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void userRole_shouldNotAccessAdminEndpoint() throws Exception {

		String token = validToken("ROLE_USER");

		mockMvc.perform(post("/api/products").header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON).content("""
						{
						  "name": "Phone",
						  "brand": "Samsung",
						  "description": "Test phone",
						  "price": 50000,
						  "stockQuantity": 10,
						  "available": true,
						  "categoryId": 1
						}
						""")).andExpect(status().isForbidden());

		verifyNoInteractions(productService);
	}

	@Test
	void userRole_shouldAccessProductGetEndpoint() throws Exception {

		String token = validToken("ROLE_USER");

		when(productService.getProductById(1L)).thenReturn(new ProductResponse(1L, "Phone", "Samsung", "Test phone",
				new BigDecimal("50000"), 10, true, null, 1L, "Electronics"));

		mockMvc.perform(get("/api/products/1").header("Authorization", "Bearer " + token)).andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Phone"));
	}

	@Test
	void adminRole_shouldCreateProduct() throws Exception {

		String token = validToken("ROLE_ADMIN");

		when(productService.addProduct(any(ProductRequest.class))).thenReturn(new ProductResponse(1L, "Phone",
				"Samsung", "Test phone", new BigDecimal("50000"), 10, true, null, 1L, "Electronics"));

		mockMvc.perform(post("/api/products").header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON).content("""
						{
						  "name": "Phone",
						  "brand": "Samsung",
						  "description": "Test phone",
						  "price": 50000,
						  "stockQuantity": 10,
						  "available": true,
						  "categoryId": 1
						}
						""")).andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("Phone"));
	}

	@Test
	void adminRole_shouldUpdateProduct() throws Exception {

		String token = validToken("ROLE_ADMIN");

		when(productService.updateProduct(eq(1L), any(ProductRequest.class)))
				.thenReturn(new ProductResponse(1L, "Updated Phone", "Samsung", "Updated phone",
						new BigDecimal("55000"), 15, true, null, 1L, "Electronics"));

		mockMvc.perform(put("/api/products/1").header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON).content("""
						{
						  "name": "Updated Phone",
						  "brand": "Samsung",
						  "description": "Updated phone",
						  "price": 55000,
						  "stockQuantity": 15,
						  "available": true,
						  "categoryId": 1
						}
						""")).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Updated Phone"));
	}

	@Test
	void adminRole_shouldDeleteProduct() throws Exception {

		String token = validToken("ROLE_ADMIN");

		mockMvc.perform(delete("/api/products/1").header("Authorization", "Bearer " + token))
				.andExpect(status().isNoContent());

		verify(productService).deleteProduct(1L);
	}

	@Test
	void supportRole_shouldAccessProductGetEndpoint() throws Exception {

		String token = validToken("ROLE_SUPPORT");

		when(productService.getProductById(1L)).thenReturn(new ProductResponse(1L, "Phone", "Samsung", "Test phone",
				new BigDecimal("50000"), 10, true, null, 1L, "Electronics"));

		mockMvc.perform(get("/api/products/1").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
	}

	@Test
	void supportRole_shouldNotCreateProduct() throws Exception {

		String token = validToken("ROLE_SUPPORT");

		mockMvc.perform(post("/api/products").header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON).content("""
						{
						  "name": "Phone",
						  "brand": "Samsung",
						  "description": "Test phone",
						  "price": 50000,
						  "stockQuantity": 10,
						  "available": true,
						  "categoryId": 1
						}
						""")).andExpect(status().isForbidden());

		verifyNoInteractions(productService);
	}


}
