
package com.ecommerce.order.client;

import java.util.Map;
import java.util.function.Supplier;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import com.ecommerce.order.client.dto.ProductResponse;

@Component
public class ProductServiceClient {

	private final RestClient restClient;
	private final String internalApiKey;

	public ProductServiceClient(RestClient productRestClient,
			@Value("${services.internal.api-key}") String internalApiKey) {

		this.restClient = productRestClient;
		this.internalApiKey = internalApiKey;
	}

	public ProductResponse getProductById(Long productId, String accessToken) {

		return executeWithRetry(() -> restClient.get().uri("/api/products/{id}", productId)
				.headers(headers -> headers.setBearerAuth(accessToken)).retrieve().body(ProductResponse.class));
	}

	public void reserveStock(Long productId, String operationId, Integer quantity, String accessToken) {

		executeWithRetry(() -> {
			restClient.post().uri("/api/products/{id}/reserve", productId).headers(headers -> {
				headers.setBearerAuth(accessToken);
				headers.set("X-Internal-Api-Key", internalApiKey);
			}).body(Map.of("operationId", operationId, "quantity", quantity)).retrieve().toBodilessEntity();

			return null;
		});
	}

	public void releaseStock(Long productId, String operationId, Integer quantity, String accessToken) {

		executeWithRetry(() -> {
			restClient.post().uri("/api/products/{id}/release", productId).headers(headers -> {
				headers.setBearerAuth(accessToken);
				headers.set("X-Internal-Api-Key", internalApiKey);
			}).body(Map.of("operationId", operationId, "quantity", quantity)).retrieve().toBodilessEntity();

			return null;
		});
	}

	private <T> T executeWithRetry(Supplier<T> operation) {

		try {
			return operation.get();

		} catch (ResourceAccessException exception) {

			// Retry once for network-level failures
			return operation.get();

		} catch (HttpServerErrorException exception) {

			int status = exception.getStatusCode().value();

			if (status == 502 || status == 503 || status == 504) {
				// Retry once for temporary gateway/server failures
				return operation.get();
			}

			throw exception;
		}
	}
}
