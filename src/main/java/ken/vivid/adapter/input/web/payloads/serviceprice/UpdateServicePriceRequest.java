package ken.vivid.adapter.input.web.payloads.serviceprice;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class UpdateServicePriceRequest {
    @NotNull @DecimalMin(value = "0.01", inclusive = true) private BigDecimal price;
    private Boolean active;
}

