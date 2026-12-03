package ken.vivid.application.port.input.serviceprice.createServicePrice;

import ken.vivid.domain.entities.article.ServicePrice;

public interface CreateServicePriceUseCase {
    ServicePrice create(CreateServicePriceCommand command);
}
