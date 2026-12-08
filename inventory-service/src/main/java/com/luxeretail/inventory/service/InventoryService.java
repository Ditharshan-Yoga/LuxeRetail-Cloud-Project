
package com.luxeretail.inventory.service;

import com.luxeretail.inventory.entity.Inventory;
import com.luxeretail.inventory.repository.InventoryRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class InventoryService {

    private final InventoryRepository inventoryRepository;

    public InventoryService(InventoryRepository inventoryRepository) {
        this.inventoryRepository = inventoryRepository;
    }

    // Add a new product
    public Inventory addProduct(Inventory inventory) {
        return inventoryRepository.save(inventory);
    }

    // Get all products
    public List<Inventory> getAllProducts() {
        return inventoryRepository.findAll();
    }

    // Get product by ID
    public Optional<Inventory> getProductById(Long id) {
        return inventoryRepository.findById(id);
    }

    // Update product
    public Inventory updateProduct(Long id, Inventory updatedInventory) {

        Inventory existingInventory = inventoryRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("Product not found"));

        existingInventory.setSku(updatedInventory.getSku());
        existingInventory.setProductName(updatedInventory.getProductName());
        existingInventory.setDescription(updatedInventory.getDescription());
        existingInventory.setPrice(updatedInventory.getPrice());
        existingInventory.setQuantity(updatedInventory.getQuantity());

        return inventoryRepository.save(existingInventory);
    }

    // Delete product
    public void deleteProduct(Long id) {
        inventoryRepository.deleteById(id);
    }

    // Deduct stock safely during order placement
    @Transactional
    public boolean deductStock(String sku, Integer quantity) {

        if (sku == null || sku.isBlank()) {
            throw new IllegalArgumentException("SKU is required");
        }

        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException(
                    "Quantity must be greater than zero");
        }

        int updatedRows = inventoryRepository.deductStock(sku, quantity);

        return updatedRows > 0;
    }

    // Restore stock when an order is cancelled
    @Transactional
    public boolean restoreStock(String sku, Integer quantity) {

        if (sku == null || sku.isBlank()) {
            throw new IllegalArgumentException("SKU is required");
        }

        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException(
                    "Quantity must be greater than zero");
        }

        Inventory inventory = inventoryRepository.findBySku(sku)
                .orElse(null);

        if (inventory == null) {
            return false;
        }

        inventory.setQuantity(
                inventory.getQuantity() + quantity);

        inventoryRepository.save(inventory);

        return true;
    }
}
