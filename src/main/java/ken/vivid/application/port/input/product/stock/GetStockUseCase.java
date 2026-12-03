package ken.vivid.application.port.input.product.stock;

import ken.vivid.domain.entities.product.Stock;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface GetStockUseCase {
    List<Stock> listAllBatches();

    List<Stock> listAvailableBatchesByProduct(Long productId);

    Optional<Stock> findBatch(Long batchId);

    BigDecimal totalQuantityByProduct(Long productId);
}
