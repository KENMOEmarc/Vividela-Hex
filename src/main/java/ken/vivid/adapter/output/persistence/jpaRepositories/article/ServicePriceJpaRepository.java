package ken.vivid.adapter.output.persistence.jpaRepositories.article;

import ken.vivid.adapter.output.persistence.jpaEntities.article.ServicePriceJpaEntity;
import ken.vivid.domain.dto.ClothingType;
import ken.vivid.domain.dto.ServiceType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.List;

public interface ServicePriceJpaRepository extends JpaRepository<ServicePriceJpaEntity, Long> {
    Optional<ServicePriceJpaEntity> findByClothingTypeAndService(ClothingType clothingType, ServiceType service);
    Optional<ServicePriceJpaEntity> findByClothingTypeAndServiceAndActiveTrue(
            ClothingType clothingType, ServiceType service);
    List<ServicePriceJpaEntity> findByActiveTrue();
    List<ServicePriceJpaEntity> findByClothingType(ClothingType clothingType);
    boolean existsByClothingTypeAndService(ClothingType clothingType, ServiceType service);
}
