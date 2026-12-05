package com.ecommerce.product.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.ecommerce.product.entity.Product;

import jakarta.persistence.LockModeType;

public interface ProductRepository extends JpaRepository<Product, Long> {
	List<Product> findByNameContainingIgnoreCase(String name);

	List<Product> findByBrandIgnoreCase(String brand);

	List<Product> findByAvailableTrue();

	@Query("SELECT p FROM Product p WHERE p.price BETWEEN :min AND :max")
	List<Product> findProductsByPriceRange(@Param("min") BigDecimal min, @Param("max") BigDecimal max);

	@Modifying
	@Query("""
	    UPDATE Product p
	    SET p.stockQuantity = p.stockQuantity + :quantity
	    WHERE p.id = :productId
	""")
	int releaseStock(
	        @Param("productId") Long productId,
	        @Param("quantity") Integer quantity
	);
	
	@Query("SELECT p FROM Product p WHERE p.category.id = :categoryId")
	List<Product> findProductsByCategory(@Param("categoryId") Long categoryId);

	@Modifying
	@Query("""
	    UPDATE Product p
	    SET p.stockQuantity = p.stockQuantity - :quantity
	    WHERE p.id = :productId
	      AND p.available = true
	      AND p.stockQuantity >= :quantity
	""")
	int reserveStock(
	        @Param("productId") Long productId,
	        @Param("quantity") Integer quantity
	);
	
	@Query("""
			    SELECT p
			    FROM Product p
			    JOIN FETCH p.category
			    WHERE p.id = :productId
			""")
	Optional<Product> findByIdWithCategory(@Param("productId") Long productId);

	@Query("""
			    SELECT p
			    FROM Product p
			    JOIN p.category c
			    WHERE c.name = :categoryName
			""")
	List<Product> findProductsByCategoryName(@Param("categoryName") String categoryName);

	@Query("""
			    SELECT p FROM Product p
			    WHERE p.stockQuantity <= :threshold
			    AND p.stockQuantity > 0
			""")
	List<Product> findProductsNeedingRestock(@Param("threshold") Integer threshold);

	@Query("""
			    SELECT p FROM Product p
			    WHERE p.stockQuantity = 0
			""")
	List<Product> findOutOfStockProducts();

	@Query("""
			    SELECT c.name, COUNT(p)
			    FROM Category c
			    LEFT JOIN c.products p
			    GROUP BY c.id, c.name
			""")
	List<Object[]> getCategoryProductCounts();

	@Query(value = """
			SELECT p FROM Product p
			JOIN FETCH p.category
			""", countQuery = """
			SELECT COUNT(p) FROM Product p
			""")
	Page<Product> findAllWithCategory(Pageable pageable);
	
	boolean existsByCategory_Id(Long categoryId);
	
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT p FROM Product p WHERE p.id = :productId")
	Optional<Product> findByIdForStockUpdate(
	        @Param("productId") Long productId
	);
}