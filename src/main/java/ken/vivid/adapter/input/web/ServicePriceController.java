package ken.vivid.adapter.input.web;

import jakarta.validation.Valid;
import ken.vivid.adapter.input.web.dto.ServicePriceDto;
import ken.vivid.adapter.input.web.payloads.ApiResponse;
import ken.vivid.adapter.input.web.payloads.serviceprice.CreateServicePriceRequest;
import ken.vivid.adapter.input.web.payloads.serviceprice.UpdateServicePriceRequest;
import ken.vivid.application.port.input.serviceprice.DeleteServicePriceUseCase;
import ken.vivid.application.port.input.serviceprice.GetServicePriceUseCase;
import ken.vivid.application.port.input.serviceprice.createServicePrice.CreateServicePriceCommand;
import ken.vivid.application.port.input.serviceprice.createServicePrice.CreateServicePriceUseCase;
import ken.vivid.application.port.input.serviceprice.updateServicePrice.UpdateServicePriceCommand;
import ken.vivid.application.port.input.serviceprice.updateServicePrice.UpdateServicePriceUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/service-prices")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'EMPLOYEE')")
public class ServicePriceController {

    private final CreateServicePriceUseCase createServicePriceUseCase;
    private final GetServicePriceUseCase getServicePriceUseCase;
    private final UpdateServicePriceUseCase updateServicePriceUseCase;
    private final DeleteServicePriceUseCase deleteServicePriceUseCase;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<ServicePriceDto>> create(@Valid @RequestBody CreateServicePriceRequest request) {
        var price = createServicePriceUseCase.create(new CreateServicePriceCommand(
                request.getClothingType(), request.getService(), request.getPrice(), request.getActive()));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Service price created", ServicePriceDto.from(price)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ServicePriceDto>>> getAll() {
        var prices = getServicePriceUseCase.getAll().stream()
                .map(ServicePriceDto::from).toList();
        return ResponseEntity.ok(ApiResponse.success("Service prices", prices));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ServicePriceDto>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Service price",
                ServicePriceDto.from(getServicePriceUseCase.getById(id))));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<ServicePriceDto>> update(@PathVariable Long id,
                                                               @Valid @RequestBody UpdateServicePriceRequest request) {
        var price = updateServicePriceUseCase.update(
                new UpdateServicePriceCommand(id, request.getPrice(), request.getActive()));
        return ResponseEntity.ok(ApiResponse.success("Service price updated", ServicePriceDto.from(price)));
    }


    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        deleteServicePriceUseCase.delete(id);
        return ResponseEntity.ok().build();
    }
}

