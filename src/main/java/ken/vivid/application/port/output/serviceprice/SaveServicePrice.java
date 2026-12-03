package ken.vivid.application.port.output.serviceprice;

import ken.vivid.domain.entities.article.ServicePrice;

public interface SaveServicePrice {
    ServicePrice save(ServicePrice servicePrice);
}
