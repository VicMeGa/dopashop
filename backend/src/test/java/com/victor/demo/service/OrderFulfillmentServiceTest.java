package com.victor.demo.service;

import com.victor.demo.client.dto.MpOrderResponse;
import com.victor.demo.dto.response.PaymentResultResponse;
import com.victor.demo.entity.Address;
import com.victor.demo.entity.Order;
import com.victor.demo.entity.OrderItem;
import com.victor.demo.entity.OrderStatus;
import com.victor.demo.entity.PaymentTransaction;
import com.victor.demo.entity.PaymentTransactionStatus;
import com.victor.demo.entity.Product;
import com.victor.demo.entity.User;
import com.victor.demo.repository.OrderRepository;
import com.victor.demo.repository.PaymentTransactionRepository;
import com.victor.demo.repository.ProductRepository;
import com.victor.demo.repository.ShipmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderFulfillmentServiceTest {

    @Mock private OrderRepository orderRepository;
    @Mock private PaymentTransactionRepository paymentTransactionRepository;
    @Mock private ProductRepository productRepository;
    @Mock private ShipmentRepository shipmentRepository;
    @Mock private CartService cartService;
    @InjectMocks private OrderFulfillmentService service;

    private Order order;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(1L);
        user.setEmail("user@test.com");
        user.setMpCustomerId("cust-1");

        Address address = new Address();
        address.setId(1L);
        address.setStreet("Calle 1");
        address.setCity("CDMX");
        address.setState("CDMX");
        address.setZipCode("01000");
        address.setCountry("MX");
        address.setIsDefault(true);

        Product product = new Product();
        product.setId(10L);
        product.setTitle("Mouse");
        product.setPrice(new BigDecimal("10.00"));
        product.setStock(5);

        OrderItem item = new OrderItem();
        item.setProduct(product);
        item.setProductTitle("Mouse");
        item.setProductImageUrl(null);
        item.setUnitPrice(new BigDecimal("10.00"));
        item.setQuantity(2);
        item.setSubtotal(new BigDecimal("20.00"));

        order = new Order();
        order.setId(100L);
        order.setUser(user);
        order.setAddress(address);
        order.setStatus(OrderStatus.PENDING);
        order.setTotal(new BigDecimal("20.00"));
        order.getOrderItems().add(item);
        item.setOrder(order);

        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));
    }

    @Test
    void approvedPaymentConfirmsOrderAndClearsCart() {
        when(paymentTransactionRepository.findByMpOrderId("MP-1")).thenReturn(Optional.empty());
        when(productRepository.decrementStock(10L, 2)).thenReturn(1);

        PaymentResultResponse result = service.apply(100L, mpOrder("processed", "20.00"), "key");

        assertThat(result.status()).isEqualTo("APPROVED");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        verify(productRepository).decrementStock(10L, 2);
        verify(shipmentRepository).save(any());
        verify(cartService).clearForUser(1L);
    }

    @Test
    void duplicateApprovedWebhookDoesNotDecrementStockTwice() {
        PaymentTransaction approved = new PaymentTransaction();
        approved.setOrder(order);
        approved.setAmount(order.getTotal());
        approved.setMpOrderId("MP-1");
        approved.setStatus(PaymentTransactionStatus.APPROVED);
        order.setStatus(OrderStatus.CONFIRMED);
        when(paymentTransactionRepository.findByMpOrderId("MP-1")).thenReturn(Optional.of(approved));

        PaymentResultResponse result = service.apply(100L, mpOrder("processed", "20.00"), null);

        assertThat(result.status()).isEqualTo("APPROVED");
        verify(productRepository, never()).decrementStock(anyLong(), anyInt());
        verify(cartService, never()).clearForUser(any());
    }

    @Test
    void rejectedPaymentKeepsOrderPending() {
        when(paymentTransactionRepository.findByMpOrderId("MP-1")).thenReturn(Optional.empty());

        PaymentResultResponse result = service.apply(100L, mpOrder("failed", "20.00"), "key");

        assertThat(result.status()).isEqualTo("REJECTED");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        verify(productRepository, never()).decrementStock(anyLong(), anyInt());
    }

    @Test
    void amountMismatchDoesNotConfirmOrder() {
        when(paymentTransactionRepository.findByMpOrderId("MP-1")).thenReturn(Optional.empty());

        PaymentResultResponse result = service.apply(100L, mpOrder("processed", "99.00"), "key");

        assertThat(result.status()).isEqualTo("REJECTED");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        verify(productRepository, never()).decrementStock(anyLong(), anyInt());
    }

    @Test
    void approvedWithoutStockCancelsOrder() {
        when(paymentTransactionRepository.findByMpOrderId("MP-1")).thenReturn(Optional.empty());
        when(productRepository.decrementStock(10L, 2)).thenReturn(0);

        PaymentResultResponse result = service.apply(100L, mpOrder("processed", "20.00"), "key");

        assertThat(result.status()).isEqualTo("REJECTED");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        verify(cartService, never()).clearForUser(any());
    }

    @Test
    void processingPaymentLeavesOrderPending() {
        when(paymentTransactionRepository.findByMpOrderId("MP-1")).thenReturn(Optional.empty());

        PaymentResultResponse result = service.apply(100L, mpOrder("action_required", "20.00"), "key");

        assertThat(result.status()).isEqualTo("PROCESSING");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        verify(productRepository, never()).decrementStock(anyLong(), anyInt());
    }

    private MpOrderResponse mpOrder(String status, String total) {
        return new MpOrderResponse(
                "MP-1",
                status,
                "accredited",
                total,
                "dopashop:100",
                new MpOrderResponse.Transactions(List.of(
                        new MpOrderResponse.Payment(
                                "PAY-1",
                                status,
                                "accredited",
                                new MpOrderResponse.PaymentMethod("visa", "credit_card", 1)
                        )
                ))
        );
    }
}
