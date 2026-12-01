package ken.vivid.adapter.input.web.dto;

import ken.vivid.domain.dto.ClothingType;
import ken.vivid.domain.dto.ServiceType;
import ken.vivid.domain.entities.service.ServicePrice;

import java.math.BigDecimal;

public record ServicePriceDto(Long id, ClothingType clothingType, ServiceType service,
                              BigDecimal price, boolean active) {

    public static ServicePriceDto from(ServicePrice servicePrice) {
        return new ServicePriceDto(servicePrice.getId(), servicePrice.getClothingType(),
                servicePrice.getService(), servicePrice.getPrice(), servicePrice.isActive());
    }
}

