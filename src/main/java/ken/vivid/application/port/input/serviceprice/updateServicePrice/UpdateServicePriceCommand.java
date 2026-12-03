package ken.vivid.application.port.input.serviceprice.updateServicePrice;

import java.math.BigDecimal;

public record UpdateServicePriceCommand(Long id, BigDecimal price, Boolean active) {}
