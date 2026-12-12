
package com.luxeretail.order.service;

import com.luxeretail.order.entity.Order;
import com.luxeretail.order.repository.OrderRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final RestClient restClient;

    public OrderService(
            OrderRepository orderRepository,
            RestClient.Builder restClientBuilder,
            @Value("${INVENTORY_SERVICE_URL:http://localhost:8081}")
            String inventoryServiceUrl) {

        this.orderRepository = orderRepository;

        this.restClient = restClientBuilder
                .baseUrl(inventoryServiceUrl)
                .build();
    }

    // Create a new order and deduct inventory stock
    public Order createOrder(Order order) {

        // Validate quantity
        if (order.getQuantity() == null ||
                order.getQuantity() <= 0) {

            throw new IllegalArgumentException(
                    "Order quantity must be greater than zero");
        }

        // Validate product SKU
        if (order.getProductSku() == null ||
                order.getProductSku().isBlank()) {

            throw new IllegalArgumentException(
                    "Product SKU is required");
        }

        // Get products from Inventory Service
        List<Map<String, Object>> products =
                restClient.get()
                        .uri("/api/inventory")
                        .retrieve()
                        .body(new ParameterizedTypeReference<
                                List<Map<String, Object>>>() {});

        if (products == null) {
            throw new RuntimeException(
                    "Unable to retrieve inventory products");
        }

        // Find product using SKU
        Map<String, Object> product = products.stream()
                .filter(item -> order.getProductSku()
                        .equals(item.get("sku")))
                .findFirst()
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Product not found: "
                                        + order.getProductSku()));

        // Get product price
        Object price = product.get("price");

        if (price == null) {
            throw new RuntimeException(
                    "Product price is unavailable");
        }

        BigDecimal unitPrice =
                new BigDecimal(price.toString());

        if (unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new RuntimeException(
                    "Invalid product price");
        }

        // Calculate total amount
        BigDecimal totalAmount = unitPrice.multiply(
                BigDecimal.valueOf(order.getQuantity()));

        order.setTotalAmount(totalAmount);

        // Generate order number
        if (order.getOrderNumber() == null ||
                order.getOrderNumber().isBlank()) {

            order.setOrderNumber(
                    "ORD-" + UUID.randomUUID()
                            .toString()
                            .substring(0, 8)
                            .toUpperCase()
            );
        }

        // Set initial order status
        order.setStatus("PENDING");

        // Deduct stock from Inventory Service
        deductInventory(
                order.getProductSku(),
                order.getQuantity());

        // Save order after successful stock deduction
        try {

            return orderRepository.save(order);

        } catch (RuntimeException exception) {

            // Restore stock if saving the order fails
            try {

                restoreInventory(
                        order.getProductSku(),
                        order.getQuantity());

            } catch (RuntimeException restoreException) {

                exception.addSuppressed(restoreException);
            }

            throw exception;
        }
    }

    // Get all orders
    public List<Order> getAllOrders() {

        return orderRepository.findAll();
    }

    // Get order by ID
    public Order getOrderById(Long id) {

        return orderRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Order not found with ID: " + id));
    }

    // Update order status
    public Order updateOrderStatus(Long id, String status) {

        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException(
                    "Order status is required");
        }

        // Use cancellation method when status is CANCELLED
        if ("CANCELLED".equalsIgnoreCase(status.trim())) {
            return cancelOrder(id);
        }

        Order order = getOrderById(id);

        if ("CANCELLED".equalsIgnoreCase(order.getStatus())) {
            throw new IllegalArgumentException(
                    "A cancelled order cannot be updated");
        }

        order.setStatus(status.trim().toUpperCase());

        return orderRepository.save(order);
    }

    // Cancel an order and restore inventory stock
    public Order cancelOrder(Long id) {

        Order order = getOrderById(id);

        // Prevent duplicate cancellation
        if ("CANCELLED".equalsIgnoreCase(order.getStatus())) {
            return order;
        }

        // Restore inventory stock
        restoreInventory(
                order.getProductSku(),
                order.getQuantity());

        // Update order status
        order.setStatus("CANCELLED");

        try {

            return orderRepository.save(order);

        } catch (RuntimeException exception) {

            // Re-deduct stock if saving the cancellation fails
            try {

                deductInventory(
                        order.getProductSku(),
                        order.getQuantity());

            } catch (RuntimeException deductException) {

                exception.addSuppressed(deductException);
            }

            throw exception;
        }
    }

    // Deduct inventory stock
    private void deductInventory(String sku, Integer quantity) {

        restClient.post()
                .uri("/api/inventory/deduct")
                .body(Map.of(
                        "sku", sku,
                        "quantity", quantity
                ))
                .retrieve()
                .toBodilessEntity();
    }

    // Restore inventory stock
    private void restoreInventory(String sku, Integer quantity) {

        restClient.post()
                .uri("/api/inventory/restore")
                .body(Map.of(
                        "sku", sku,
                        "quantity", quantity
                ))
                .retrieve()
                .toBodilessEntity();
    }

    // Delete an order
    public void deleteOrder(Long id) {

        Order order = getOrderById(id);

        // Restore stock before deleting an active order
        if (!"CANCELLED".equalsIgnoreCase(order.getStatus())) {

            restoreInventory(
                    order.getProductSku(),
                    order.getQuantity());
        }

        orderRepository.deleteById(id);
    }
}
