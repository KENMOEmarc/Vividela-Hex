package ken.vivid.acceptance;

import ken.vivid.application.port.input.order.createOrder.CreateOrderCommand;
import ken.vivid.application.port.input.order.updateOrder.UpdateOrderCommand;
import ken.vivid.application.port.input.payment.recordPayment.RecordPaymentCommand;
import ken.vivid.application.service.order.OrderService;
import ken.vivid.application.service.payment.PaymentService;
import ken.vivid.domain.dto.MovementType;
import ken.vivid.domain.entities.order.Order;
import ken.vivid.domain.entities.payment.PaymentMethodType;
import ken.vivid.domain.exception.InvalidRequestException;
import ken.vivid.domain.exception.InvalidStateTransitionException;
import ken.vivid.adapter.output.persistence.adapter.order.OrderPersistenceAdapter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
@SpringBootTest(webEnvironment = WebEnvironment.NONE)
class OrderPaymentPersistenceIT {

    @Container
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.flyway.enabled", () -> "true");
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private OrderService orderService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private OrderPersistenceAdapter orderAdapter;

    @Test
    void orderWithPaymentsCannotBeDeleted() {
        Long userId = insertUser("delete-guard");
        Long orderId = orderService.create(new CreateOrderCommand(userId, null, null,
                new BigDecimal("50.00"), BigDecimal.ZERO)).getId();
        paymentService.record(payment(orderId, "50.00", "ref-delete-guard", userId));

        assertThatThrownBy(() -> orderService.delete(orderId))
                .isInstanceOf(InvalidStateTransitionException.class);

        assertThat(orderAdapter.loadOrderById(orderId)).isPresent();
    }

    @Test
    void concurrentPaymentsNeverExceedTheNetAmountDue() throws Exception {
        Long userId = insertUser("concurrent");
        Long orderId = orderService.create(new CreateOrderCommand(userId, null, null,
                new BigDecimal("100.00"), BigDecimal.ZERO)).getId();

        int attempts = 2;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(attempts);
        List<Future<Boolean>> results = new ArrayList<>();
        try {
            for (int i = 0; i < attempts; i++) {
                String reference = "ref-concurrent-" + i;
                results.add(pool.submit(() -> {
                    start.await();
                    try {
                        paymentService.record(payment(orderId, "60.00", reference, userId));
                        return true;
                    } catch (InvalidRequestException overpayment) {
                        return false;
                    }
                }));
            }
            start.countDown();

            long accepted = 0;
            for (Future<Boolean> result : results) {
                if (result.get()) {
                    accepted++;
                }
            }
            assertThat(accepted).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void deliveringAPaidOrderLocksItAgainstFurtherChanges() {
        Long userId = insertUser("deliver-lock");
        Long orderId = orderService.create(new CreateOrderCommand(userId, null, null,
                new BigDecimal("40.00"), BigDecimal.ZERO)).getId();
        paymentService.record(payment(orderId, "40.00", "ref-deliver-lock", userId));
        paymentService.confirm(paymentIdFor(orderId), userId);

        Order delivered = orderService.update(new UpdateOrderCommand(
                orderId, null, MovementType.OrderStatus.DELIVERED, null, BigDecimal.ZERO));

        assertThat(delivered.getStatus()).isEqualTo(MovementType.OrderStatus.DELIVERED);
        assertThatThrownBy(() -> orderService.update(new UpdateOrderCommand(
                orderId, null, null, "late note", BigDecimal.ZERO)))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    private Long paymentIdFor(Long orderId) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM payments WHERE order_id = ? ORDER BY id LIMIT 1", Long.class, orderId);
    }

    private RecordPaymentCommand payment(Long orderId, String amount, String reference, Long userId) {
        return new RecordPaymentCommand(orderId, PaymentMethodType.CASH, new BigDecimal(amount),
                "555-0100", reference, userId);
    }

    private Long insertUser(String username) {
        jdbcTemplate.update("INSERT INTO users (role, first_name, last_name, user_name, email, password, is_active) "
                + "VALUES ('CUSTOMER', 'Test', 'User', ?, ?, 'secret', 1)", username, username + "@example.test");
        return jdbcTemplate.queryForObject("SELECT id FROM users WHERE user_name = ?", Long.class, username);
    }
}
