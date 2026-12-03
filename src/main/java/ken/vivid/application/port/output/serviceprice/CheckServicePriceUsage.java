package ken.vivid.application.port.output.serviceprice;

import ken.vivid.domain.dto.ClothingType;
import ken.vivid.domain.dto.ServiceType;

public interface CheckServicePriceUsage {
    boolean isApplied(ClothingType clothingType, ServiceType service);
}