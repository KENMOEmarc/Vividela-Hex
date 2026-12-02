package ken.vivid.application.service.product;

import ken.vivid.domain.exception.InvalidRequestException;
import ken.vivid.domain.exception.ResourceNotFoundException;
import ken.vivid.domain.exception.product.InsufficientStockException;
import ken.vivid.application.port.input.product.stock.adjustStock.AdjustStockCommand;
import ken.vivid.application.port.input.product.stock.consumeStock.ConsumeStockCommand;
import ken.vivid.application.port.input.product.stock.registerStock.RegisterStockCommand;
import ken.vivid.application.port.output.TransactionRunner;
import ken.vivid.support.DirectTransactionRunner;
import ken.vivid.application.port.output.product.LoadProduct;
import ken.vivid.application.port.output.product.SaveProductRegistration;
import ken.vivid.application.port.output.product.stock.DebitStock;
import ken.vivid.application.port.output.product.stock.LoadStock;
import ken.vivid.application.port.output.product.stock.SaveStock;
import ken.vivid.application.port.output.product.stock.movement.SaveStockMovement;
import ken.vivid.domain.dto.MovementType;
import ken.vivid.domain.dto.RegistrationType;
import ken.vivid.domain.entities.product.Product;
import ken.vivid.domain.entities.product.ProductRegistration;
import ken.vivid.domain.entities.product.Stock;
import ken.vivid.domain.entities.product.StockMovement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static ken.vivid.support.ProductTestBuilder.aProduct;
import static ken.vivid.support.StockTestBuilder.aBatch;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Unit tests for {@link StockService}: stock entry, consumption and
 * adjustment, with all output ports mocked.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("StockService (application)")
class StockServiceTest {

    @Mock
    private LoadProduct loadProduct;
    @Mock
    private LoadStock loadStock;
    @Mock
    private SaveStock saveStock;
    @Mock
    private SaveProductRegistration saveProductRegistration;
    @Mock
    private SaveStockMovement saveStockMovement;
    @Mock
    private DebitStock debitStock;
    @Mock
    private StockAllocationPolicy stockAllocationPolicy;

    @Spy
    private Clock clock = Clock.fixed(Instant.parse("2025-01-01T10:00:00Z"), ZoneOffset.UTC);
    @Spy
    private TransactionRunner transactionRunner = new DirectTransactionRunner();

    @InjectMocks
    private StockService stockService;

    @Captor
    private ArgumentCaptor<StockMovement> movementCaptor;

    @Nested
    @DisplayName("register (stock entry)")
    class Register {

        @Test
        @DisplayName("rejects a zero or negative quantity without touching persistence")
        void registerShouldRejectNonPositiveQuantity() {
            assertThatThrownBy(() -> stockService.register(command(BigDecimal.ZERO)))
                    .isInstanceOf(InvalidRequestException.class)
                    .hasMessageContaining("strictly positive");
            assertThatThrownBy(() -> stockService.register(command(new BigDecimal("-5"))))
                    .isInstanceOf(InvalidRequestException.class);
            assertThatThrownBy(() -> stockService.register(command(null)))
                    .isInstanceOf(InvalidRequestException.class);

            verifyNoInteractions(loadProduct, saveStock, saveProductRegistration, saveStockMovement);
        }

        @Test
        @DisplayName("fails when the referenced product does not exist")
        void registerShouldThrowWhenProductNotFound() {
            given(loadProduct.loadById(1L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> stockService.register(command(BigDecimal.TEN)))
                    .isInstanceOf(ResourceNotFoundException.class);

            verifyNoInteractions(saveStock, saveProductRegistration, saveStockMovement);
        }

        @Test
        @DisplayName("creates the batch, the registration and the restock movement")
        void registerShouldSaveLotRegistrationAndRestockMovement() {
            Product product = aProduct().withId(1L).build();
            given(loadProduct.loadById(1L)).willReturn(Optional.of(product));
            given(saveStock.save(any(Stock.class))).willAnswer(invocation -> {
                Stock lot = invocation.getArgument(0);
                return Stock.restoreStock(7L, lot.getProductId(), lot.getQuantity(), lot.getUpdatedAt(),
                        lot.getEntryDate(), lot.getUnitPrice(), lot.getExpirationDate(), lot.getCreatedAt());
            });

            stockService.register(command(BigDecimal.TEN));

            verify(saveStock).save(any(Stock.class));
            verify(saveProductRegistration).save(any(ProductRegistration.class));
            verify(saveStockMovement).save(movementCaptor.capture());
            assertThat(movementCaptor.getValue().getMovementType()).isEqualTo(MovementType.RESTOCK);
            assertThat(movementCaptor.getValue().getQuantity()).isEqualByComparingTo("10");
        }

        private RegisterStockCommand command(BigDecimal quantity) {
            return new RegisterStockCommand(1L, 99L, quantity, new BigDecimal("500"),
                    clock.instant().minusSeconds(60), LocalDate.now(clock).plusDays(30),
                    RegistrationType.IN, "Supplier delivery");
        }
    }

    @Nested
    @DisplayName("consume (stock issue)")
    class Consume {

        @Test
        @DisplayName("rejects a zero or negative quantity")
        void consumeShouldRejectNonPositiveQuantity() {
            assertThatThrownBy(() -> stockService.consume(
                    new ConsumeStockCommand(1L, 99L, BigDecimal.ZERO, "note")))
                    .isInstanceOf(InvalidRequestException.class);
            assertThatThrownBy(() -> stockService.consume(
                    new ConsumeStockCommand(1L, 99L, null, "note")))
                    .isInstanceOf(InvalidRequestException.class);

            verifyNoInteractions(loadProduct, loadStock, stockAllocationPolicy, debitStock, saveStockMovement);
        }

        @Test
        @DisplayName("fails when the product does not exist")
        void consumeShouldThrowWhenProductNotFound() {
            given(loadProduct.loadById(1L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> stockService.consume(
                    new ConsumeStockCommand(1L, 99L, BigDecimal.TEN, "note")))
                    .isInstanceOf(ResourceNotFoundException.class);

            verifyNoInteractions(stockAllocationPolicy, debitStock, saveStockMovement);
        }

        @Test
        @DisplayName("debits each allocated batch atomically and traces a consumption movement")
        void consumeShouldDebitEachAllocatedLotAndTraceAMovement() {
            Stock batch = aBatch().withId(7L).withProductId(1L).withQuantity("10").build();
            given(loadProduct.loadById(1L)).willReturn(Optional.of(aProduct().withId(1L).build()));
            given(loadStock.loadAvailableByProductOrderedByExpiration(1L)).willReturn(List.of(batch));
            given(stockAllocationPolicy.allocate(List.of(batch), new BigDecimal("4")))
                    .willReturn(List.of(new StockAllocationPolicy.Allocation(batch, new BigDecimal("4"))));
            given(debitStock.debit(7L, new BigDecimal("4"), clock.instant())).willReturn(true);

            stockService.consume(new ConsumeStockCommand(1L, 99L, new BigDecimal("4"), "Pressing workshop"));

            verify(debitStock).debit(7L, new BigDecimal("4"), clock.instant());
            verify(saveStockMovement).save(movementCaptor.capture());
            assertThat(movementCaptor.getValue().getMovementType()).isEqualTo(MovementType.CONSUMPTION);
            assertThat(movementCaptor.getValue().getQuantity()).isEqualByComparingTo("4");
            assertThat(movementCaptor.getValue().getNotes()).contains("Pressing workshop");
        }

        @Test
        @DisplayName("fails and traces nothing when a batch cannot be debited (concurrent consumption)")
        void consumeShouldFailWithoutMovementWhenDebitIsRefused() {
            Stock batch = aBatch().withId(7L).withProductId(1L).withQuantity("10").build();
            given(loadProduct.loadById(1L)).willReturn(Optional.of(aProduct().withId(1L).build()));
            given(loadStock.loadAvailableByProductOrderedByExpiration(1L)).willReturn(List.of(batch));
            given(stockAllocationPolicy.allocate(List.of(batch), BigDecimal.TEN))
                    .willReturn(List.of(new StockAllocationPolicy.Allocation(batch, BigDecimal.TEN)));
            given(debitStock.debit(7L, BigDecimal.TEN, clock.instant())).willReturn(false);

            assertThatThrownBy(() -> stockService.consume(
                    new ConsumeStockCommand(1L, 99L, BigDecimal.TEN, "note")))
                    .isInstanceOf(InsufficientStockException.class);

            verify(saveStockMovement, never()).save(any(StockMovement.class));
        }

        @Test
        @DisplayName("debits batches in ascending id order to avoid lock-order deadlocks")
        void consumeShouldDebitBatchesInAscendingIdOrder() {
            Stock first = aBatch().withId(9L).withProductId(1L).withQuantity("5").build();
            Stock second = aBatch().withId(3L).withProductId(1L).withQuantity("5").build();
            given(loadProduct.loadById(1L)).willReturn(Optional.of(aProduct().withId(1L).build()));
            given(loadStock.loadAvailableByProductOrderedByExpiration(1L)).willReturn(List.of(first, second));
            given(stockAllocationPolicy.allocate(List.of(first, second), new BigDecimal("8")))
                    .willReturn(List.of(
                            new StockAllocationPolicy.Allocation(first, new BigDecimal("5")),
                            new StockAllocationPolicy.Allocation(second, new BigDecimal("3"))));
            given(debitStock.debit(any(), any(), any())).willReturn(true);

            stockService.consume(new ConsumeStockCommand(1L, 99L, new BigDecimal("8"), "note"));

            InOrder order = inOrder(debitStock);
            order.verify(debitStock).debit(3L, new BigDecimal("3"), clock.instant());
            order.verify(debitStock).debit(9L, new BigDecimal("5"), clock.instant());
        }
    }

    @Nested
    @DisplayName("adjust (inventory adjustment)")
    class Adjust {

        @Test
        @DisplayName("rejects a negative stock level")
        void adjustShouldRejectNegativeStockLevel() {
            assertThatThrownBy(() -> stockService.adjust(
                    new AdjustStockCommand(7L, 99L, new BigDecimal("-1"), "Inventory")))
                    .isInstanceOf(InvalidRequestException.class);
            assertThatThrownBy(() -> stockService.adjust(
                    new AdjustStockCommand(7L, 99L, null, "Inventory")))
                    .isInstanceOf(InvalidRequestException.class);

            verifyNoInteractions(loadStock, saveStock, saveStockMovement);
        }

        @Test
        @DisplayName("fails when the batch to adjust does not exist")
        void adjustShouldThrowWhenLotNotFound() {
            given(loadStock.loadById(404L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> stockService.adjust(
                    new AdjustStockCommand(404L, 99L, BigDecimal.TEN, "Inventory")))
                    .isInstanceOf(ResourceNotFoundException.class);

            verifyNoInteractions(saveStock, saveStockMovement);
        }

        @Test
        @DisplayName("generates no movement when the declared level equals the current level")
        void adjustShouldDoNothingWhenLevelIsUnchanged() {
            Stock batch = aBatch().withId(7L).withQuantity("10").build();
            given(loadStock.loadById(7L)).willReturn(Optional.of(batch));

            stockService.adjust(new AdjustStockCommand(7L, 99L, new BigDecimal("10.00"), "Inventory"));

            assertThat(batch.getQuantity()).isEqualByComparingTo("10");
            verifyNoInteractions(saveStock, saveStockMovement);
        }

        @Test
        @DisplayName("aligns the batch quantity and traces an adjustment movement")
        void adjustShouldAlignLotQuantityAndTraceAnAdjustmentMovement() {
            Stock batch = aBatch().withId(7L).withQuantity("10").build();
            given(loadStock.loadById(7L)).willReturn(Optional.of(batch));

            stockService.adjust(new AdjustStockCommand(7L, 99L, new BigDecimal("4"), "Monthly inventory"));

            assertThat(batch.getQuantity()).isEqualByComparingTo("4");
            verify(saveStock).save(batch);
            verify(saveStockMovement).save(movementCaptor.capture());
            assertThat(movementCaptor.getValue().getMovementType()).isEqualTo(MovementType.ADJUSTMENT);
            // the signed gap is traced: 4 - 10 = -6
            assertThat(movementCaptor.getValue().getQuantity()).isEqualByComparingTo("-6");
        }

        @Test
        @DisplayName("traces a positive delta when the level increases")
        void adjustShouldTracePositiveDeltaWhenLevelIncreases() {
            Stock batch = aBatch().withId(7L).withQuantity("4").build();
            given(loadStock.loadById(7L)).willReturn(Optional.of(batch));

            stockService.adjust(new AdjustStockCommand(7L, 99L, new BigDecimal("10"), "Found stock"));

            verify(saveStockMovement).save(movementCaptor.capture());
            assertThat(movementCaptor.getValue().getQuantity()).isEqualByComparingTo("6");
        }
    }

    @Nested
    @DisplayName("totalQuantityByProduct")
    class TotalQuantity {

        @Test
        @DisplayName("returns the sum of all batches of the product")
        void totalShouldReturnSumOfBatches() {
            given(loadProduct.loadById(1L)).willReturn(Optional.of(aProduct().withId(1L).build()));
            given(loadStock.totalQuantityByProduct(1L)).willReturn(new BigDecimal("25.5"));

            assertThat(stockService.totalQuantityByProduct(1L)).isEqualByComparingTo("25.5");
        }

        @Test
        @DisplayName("returns zero when the product has no stock")
        void totalShouldReturnZeroWhenNoStock() {
            given(loadProduct.loadById(1L)).willReturn(Optional.of(aProduct().withId(1L).build()));
            given(loadStock.totalQuantityByProduct(1L)).willReturn(null);

            assertThat(stockService.totalQuantityByProduct(1L)).isEqualByComparingTo("0");
        }

        @Test
        @DisplayName("fails when the product does not exist")
        void totalShouldFailWhenProductNotFound() {
            given(loadProduct.loadById(404L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> stockService.totalQuantityByProduct(404L))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }
}