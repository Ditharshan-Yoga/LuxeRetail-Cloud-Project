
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

    // Create order, calculate price and deduct stock
    public Order createOrder(Order order) {

        if (order.getQuantity() == null ||
                order.getQuantity() <= 0) {

            throw new IllegalArgumentException(
                    "Order quantity must be greater than zero");
        }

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

        // Find the requested product using SKU
        Map<String, Object> product = products.stream()
                .filter(item -> order.getProductSku()
                        .equals(item.get("sku")))
                .findFirst()
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Product not found"));

        // Get actual product price
        BigDecimal unitPrice =
                new BigDecimal(product.get("price").toString());

        // Calculate total amount automatically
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

        // Save order after successful stock deduction
        order.setStatus("PENDING");

        return orderRepository.save(order);
    }

    // Get all orders
    public List<Order> getAllOrders() {
        return orderRepository.findAll();
    }

    // Get order by ID
    public Order getOrderById(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("Order not found"));
    }

    // Update order status
    public Order updateOrderStatus(Long id, String status) {

        Order order = getOrderById(id);

        order.setStatus(status);

        return orderRepository.save(order);
    }

    // Cancel an order
    public Order cancelOrder(Long id) {

        Order order = getOrderById(id);

        order.setStatus("CANCELLED");

        return orderRepository.save(order);
    }

    // Delete an order
    public void deleteOrder(Long id) {

        if (!orderRepository.existsById(id)) {
            throw new RuntimeException("Order not found");
        }

        orderRepository.deleteById(id);
    }
}
