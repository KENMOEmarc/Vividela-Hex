package ken.vivid.adapter.output.persistence.adapter.article;

import ken.vivid.adapter.output.persistence.jpaEntities.article.ServicePriceJpaEntity;
import ken.vivid.adapter.output.persistence.jpaRepositories.article.ServicePriceJpaRepository;
import ken.vivid.application.port.output.serviceprice.DeleteServicePrice;
import ken.vivid.application.port.output.serviceprice.LoadServicePrice;
import ken.vivid.application.port.output.serviceprice.LoadServicePriceCatalog;
import ken.vivid.application.port.output.serviceprice.SaveServicePrice;
import ken.vivid.domain.dto.ClothingType;
import ken.vivid.domain.dto.ServiceType;
import ken.vivid.domain.entities.article.ServicePrice;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class ServicePricePersistenceAdapter implements LoadServicePrice,
        LoadServicePriceCatalog, SaveServicePrice, DeleteServicePrice {

    private final ServicePriceJpaRepository jpaRepository;

    @Override
    public Optional<ServicePrice> loadActiveByClothingTypeAndService(ClothingType clothingType, ServiceType service) {
        return jpaRepository.findByClothingTypeAndServiceAndActiveTrue(clothingType, service)
                .map(this::toDomain);
    }

    @Override
    public Optional<ServicePrice> loadById(Long id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public List<ServicePrice> loadAll() {
        return jpaRepository.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    public List<ServicePrice> loadAllActive() {
        return jpaRepository.findByActiveTrue().stream().map(this::toDomain).toList();
    }

    @Override
    public List<ServicePrice> loadByClothingType(ClothingType clothingType) {
        return jpaRepository.findByClothingType(clothingType).stream().map(this::toDomain).toList();
    }

    @Override
    public boolean existsByClothingTypeAndService(ClothingType clothingType, ServiceType service) {
        return jpaRepository.existsByClothingTypeAndService(clothingType, service);
    }

    @Override
    public Optional<ServicePrice> loadByClothingTypeAndService(ClothingType clothingType, ServiceType service) {
        return jpaRepository.findByClothingTypeAndService(clothingType, service).map(this::toDomain);
    }

    @Override
    public ServicePrice save(ServicePrice servicePrice) {
        ServicePriceJpaEntity entity = toEntity(servicePrice);
        return toDomain(jpaRepository.save(entity));
    }

    @Override
    public void delete(Long id) {
        jpaRepository.deleteById(id);
    }

    private ServicePrice toDomain(ServicePriceJpaEntity entity) {
        return ServicePrice.restore(
                entity.getId(),
                entity.getClothingType(),
                entity.getService(),
                entity.getPrice(),
                entity.isActive(),
                entity.getCreatedAt());
    }

    private ServicePriceJpaEntity toEntity(ServicePrice servicePrice) {
        return ServicePriceJpaEntity.builder()
                .id(servicePrice.getId())
                .clothingType(servicePrice.getClothingType())
                .service(servicePrice.getService())
                .price(servicePrice.getPrice())
                .active(servicePrice.isActive())
                .createdAt(servicePrice.getCreatedAt())
                .build();
    }
}
