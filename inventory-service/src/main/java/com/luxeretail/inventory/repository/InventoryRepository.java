
package com.luxeretail.inventory.repository;

import com.luxeretail.inventory.entity.Inventory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {

    // Find product using SKU
    Optional<Inventory> findBySku(String sku);

    // Deduct stock only when sufficient quantity is available
    @Modifying
    @Query("""
        UPDATE Inventory i
        SET i.quantity = i.quantity - :quantity
        WHERE i.sku = :sku
        AND i.quantity >= :quantity
    """)
    int deductStock(
            @Param("sku") String sku,
            @Param("quantity") Integer quantity
    );
}
