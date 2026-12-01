package com.victor.demo.controller;

import com.victor.demo.dto.request.CreateOrderRequest;
import com.victor.demo.dto.response.OrderResponse;
import com.victor.demo.service.OrderService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private static final Logger log = LoggerFactory.getLogger(OrderController.class);

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(@Valid @RequestBody CreateOrderRequest request) {
        log.info("[CONTROLLER] POST /api/orders");
        return ResponseEntity.ok(orderService.createOrder(request));
    }

    @GetMapping("/mine")
    public ResponseEntity<List<OrderResponse>> findMyOrders() {
        log.debug("[CONTROLLER] GET /api/orders/mine");
        return ResponseEntity.ok(orderService.findAllForCurrentUser());
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderResponse> findById(@PathVariable Long id) {
        log.debug("[CONTROLLER] GET /api/orders/{}", id);
        return ResponseEntity.ok(orderService.findByIdForCurrentUser(id));
    }
}
