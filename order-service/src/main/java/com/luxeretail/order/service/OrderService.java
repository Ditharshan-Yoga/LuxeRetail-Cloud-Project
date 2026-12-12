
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

    // Create a new order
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

        // Deduct stock from Inventory Service
        restClient.post()
                .uri("/api/inventory/deduct")
                .body(Map.of(
                        "sku", order.getProductSku(),
                        "quantity", order.getQuantity()
                ))
                .retrieve()
                .toBodilessEntity();

        // Set initial order status
        order.setStatus("PENDING");

        // Save order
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

        Order order = getOrderById(id);

        order.setStatus(status.toUpperCase());

        return orderRepository.save(order);
    }

    // Cancel an order and restore inventory
    public Order cancelOrder(Long id) {

        Order order = getOrderById(id);

        // Prevent duplicate cancellation and stock restoration
        if ("CANCELLED".equalsIgnoreCase(order.getStatus())) {
            return order;
        }

        // Restore inventory only if the order was not already cancelled
        restoreInventory(
                order.getProductSku(),
                order.getQuantity());

        // Update order status
        order.setStatus("CANCELLED");

        return orderRepository.save(order);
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

        if (!orderRepository.existsById(id)) {
            throw new RuntimeException(
                    "Order not found with ID: " + id);
        }

        orderRepository.deleteById(id);
    }
}
