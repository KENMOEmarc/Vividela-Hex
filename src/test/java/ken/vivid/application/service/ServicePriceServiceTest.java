package ken.vivid.application.service;

import ken.vivid.application.port.output.serviceprice.CheckServicePriceUsage;
import ken.vivid.application.port.output.serviceprice.DeleteServicePrice;
import ken.vivid.application.port.output.serviceprice.LoadServicePriceCatalog;
import ken.vivid.application.port.output.serviceprice.SaveServicePrice;
import ken.vivid.application.port.input.serviceprice.createServicePrice.CreateServicePriceCommand;
import ken.vivid.application.port.input.serviceprice.updateServicePrice.UpdateServicePriceCommand;
import ken.vivid.domain.dto.ClothingType;
import ken.vivid.domain.dto.ServiceType;
import ken.vivid.domain.entities.article.AppliedService;
import ken.vivid.domain.entities.article.ServicePrice;
import ken.vivid.domain.exception.DuplicateResourceException;
import ken.vivid.domain.exception.InvalidRequestException;
import ken.vivid.domain.exception.InvalidStateTransitionException;
import ken.vivid.domain.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ServicePriceServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    @Mock
    private LoadServicePriceCatalog loadCatalog;
    @Mock
    private SaveServicePrice saveServicePrice;
    @Mock
    private DeleteServicePrice deleteServicePrice;
    @Mock
    private CheckServicePriceUsage checkServicePriceUsage;
    @Mock
    private Clock clock;
    @InjectMocks
    private ServicePriceService service;

    @BeforeEach
    void setClock() {
        lenient().when(clock.instant()).thenReturn(NOW);
    }

    @Test
    void createsActivePriceWithTimestampByDefault() {
        given(loadCatalog.existsByClothingTypeAndService(ClothingType.SHIRT, ServiceType.WASH)).willReturn(false);
        given(saveServicePrice.save(any(ServicePrice.class))).willAnswer(invocation -> invocation.getArgument(0));

        ServicePrice created = service.create(new CreateServicePriceCommand(
                ClothingType.SHIRT, ServiceType.WASH, new BigDecimal("500"), null));

        assertThat(created.isActive()).isTrue();
        assertThat(created.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void rejectsDuplicateCombination() {
        given(loadCatalog.existsByClothingTypeAndService(ClothingType.SHIRT, ServiceType.WASH)).willReturn(true);

        assertThatThrownBy(() -> service.create(new CreateServicePriceCommand(
                ClothingType.SHIRT, ServiceType.WASH, new BigDecimal("500"), true)))
                .isInstanceOf(DuplicateResourceException.class);

        verifyNoInteractions(saveServicePrice);
    }

    @Test
    void mapsInvalidPriceToBadRequest() {
        given(loadCatalog.existsByClothingTypeAndService(ClothingType.SHIRT, ServiceType.WASH)).willReturn(false);

        assertThatThrownBy(() -> service.create(new CreateServicePriceCommand(
                ClothingType.SHIRT, ServiceType.WASH, BigDecimal.ZERO, null)))
                .isInstanceOf(InvalidRequestException.class);

        verifyNoInteractions(saveServicePrice);
    }

    @Test
    void updatesPriceWithoutChangingPreviouslyAppliedPrice() {
        ServicePrice price = ServicePrice.restore(1L, ClothingType.SHIRT, ServiceType.WASH,
                new BigDecimal("500"), true, NOW);
        AppliedService applied = new AppliedService(ServiceType.WASH, price.getPrice());
        given(loadCatalog.loadById(1L)).willReturn(Optional.of(price));
        given(saveServicePrice.save(price)).willReturn(price);

        service.update(new UpdateServicePriceCommand(1L, new BigDecimal("650"), null));

        assertThat(applied.appliedPrice()).isEqualByComparingTo("500.00");
        assertThat(price.getPrice()).isEqualByComparingTo("650.00");
    }

    @Test
    void doesNotSaveWhenUpdateLeavesPriceAndActiveFlagUnchanged() {
        ServicePrice price = ServicePrice.restore(1L, ClothingType.SHIRT, ServiceType.WASH,
                new BigDecimal("500"), true, NOW);
        given(loadCatalog.loadById(1L)).willReturn(Optional.of(price));

        service.update(new UpdateServicePriceCommand(1L, new BigDecimal("500.00"), true));

        verifyNoInteractions(saveServicePrice);
    }

    @Test
    void refusesToDeletePriceAlreadyUsedByArticle() {
        ServicePrice price = ServicePrice.restore(1L, ClothingType.SHIRT, ServiceType.WASH,
                new BigDecimal("500"), true, NOW);
        given(loadCatalog.loadById(1L)).willReturn(Optional.of(price));
        given(checkServicePriceUsage.isApplied(ClothingType.SHIRT, ServiceType.WASH)).willReturn(true);

        assertThatThrownBy(() -> service.delete(1L))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("deactivate");

        verifyNoInteractions(deleteServicePrice);
    }

    @Test
    void deletesUnusedPrice() {
        ServicePrice price = ServicePrice.restore(1L, ClothingType.SHIRT, ServiceType.WASH,
                new BigDecimal("500"), true, NOW);
        given(loadCatalog.loadById(1L)).willReturn(Optional.of(price));
        given(checkServicePriceUsage.isApplied(ClothingType.SHIRT, ServiceType.WASH)).willReturn(false);

        service.delete(1L);

        verify(deleteServicePrice).delete(1L);
    }

    @Test
    void returnsNotFoundWhenUpdatingMissingPrice() {
        given(loadCatalog.loadById(404L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(new UpdateServicePriceCommand(404L,
                new BigDecimal("500"), null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}