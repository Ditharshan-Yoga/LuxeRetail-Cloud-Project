
package com.luxeretail.inventory.controller;

import com.luxeretail.inventory.entity.Inventory;
import com.luxeretail.inventory.service.InventoryService;
import com.luxeretail.inventory.dto.StockDeductionRequest;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/inventory")
@CrossOrigin(origins = "*")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    // Add a new product
    @PostMapping
    public ResponseEntity<Inventory> addProduct(
            @RequestBody Inventory inventory) {

        Inventory savedProduct = inventoryService.addProduct(inventory);

        return new ResponseEntity<>(savedProduct, HttpStatus.CREATED);
    }

    // Get all products
    @GetMapping
    public ResponseEntity<List<Inventory>> getAllProducts() {

        return ResponseEntity.ok(
                inventoryService.getAllProducts());
    }

    // Get product by ID
    @GetMapping("/{id}")
    public ResponseEntity<Inventory> getProductById(
            @PathVariable Long id) {

        return inventoryService.getProductById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // Update product
    @PutMapping("/{id}")
    public ResponseEntity<Inventory> updateProduct(
            @PathVariable Long id,
            @RequestBody Inventory inventory) {

        try {
            Inventory updatedProduct =
                    inventoryService.updateProduct(id, inventory);

            return ResponseEntity.ok(updatedProduct);

        } catch (RuntimeException exception) {
            return ResponseEntity.notFound().build();
        }
    }

    // Delete product
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProduct(
            @PathVariable Long id) {

        if (inventoryService.getProductById(id).isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        inventoryService.deleteProduct(id);

        return ResponseEntity.noContent().build();
    }

    // Deduct stock safely
    @PostMapping("/deduct")
    public ResponseEntity<String> deductStock(
            @RequestBody StockDeductionRequest request) {

        boolean deducted = inventoryService.deductStock(
                request.getSku(),
                request.getQuantity()
        );

        if (deducted) {
            return ResponseEntity.ok(
                    "Stock deducted successfully");
        }

        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body("Insufficient stock or product not found");
    }

    // Restore stock when an order is cancelled
    @PostMapping("/restore")
    public ResponseEntity<String> restoreStock(
            @RequestBody StockDeductionRequest request) {

        boolean restored = inventoryService.restoreStock(
                request.getSku(),
                request.getQuantity()
        );

        if (restored) {
            return ResponseEntity.ok(
                    "Stock restored successfully");
        }

        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body("Product not found");
    }
}
