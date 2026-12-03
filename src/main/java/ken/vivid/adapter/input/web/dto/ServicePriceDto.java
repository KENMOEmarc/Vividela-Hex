package ken.vivid.adapter.input.web.dto;

import ken.vivid.domain.dto.ClothingType;
import ken.vivid.domain.dto.ServiceType;
import ken.vivid.domain.entities.article.ServicePrice;

import java.math.BigDecimal;
import java.time.Instant;

public record ServicePriceDto(Long id, ClothingType clothingType, ServiceType service,
                              BigDecimal price, boolean active, Instant createdAt) {

    public static ServicePriceDto from(ServicePrice servicePrice) {
        return new ServicePriceDto(servicePrice.getId(), servicePrice.getClothingType(),
                servicePrice.getService(), servicePrice.getPrice(), servicePrice.isActive(), servicePrice.getCreatedAt());
    }
}

