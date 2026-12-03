package ken.vivid.application.port.output.serviceprice;

import ken.vivid.domain.dto.ClothingType;
import ken.vivid.domain.dto.ServiceType;
import ken.vivid.domain.entities.article.ServicePrice;

import java.util.List;
import java.util.Optional;

/**
 * Read access to service prices, as needed by the Article module.
 * The active lookup returns an empty result for unknown or deactivated
 * combinations. Implemented by the ServicePrice module's persistence adapter.
 */
public interface LoadServicePrice {
    Optional<ServicePrice> loadById(Long id);
    List<ServicePrice> loadAll();
    Optional<ServicePrice> loadByClothingTypeAndService(ClothingType clothingType, ServiceType service);
    Optional<ServicePrice> loadActiveByClothingTypeAndService(ClothingType clothingType, ServiceType service);
}
