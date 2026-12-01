package ken.vivid.adapter.input.web;

import jakarta.validation.Valid;
import ken.vivid.adapter.input.web.dto.ServicePriceDto;
import ken.vivid.adapter.input.web.payloads.ApiResponse;
import ken.vivid.adapter.input.web.payloads.serviceprice.CreateServicePriceRequest;
import ken.vivid.adapter.input.web.payloads.serviceprice.UpdateServicePriceRequest;
import ken.vivid.application.port.input.serviceprice.DeleteServicePriceUseCase;
import ken.vivid.application.port.input.serviceprice.GetServicePriceUseCase;
import ken.vivid.application.port.input.serviceprice.ManageServicePriceStatusUseCase;
import ken.vivid.application.port.input.serviceprice.createServicePrice.CreateServicePriceCommand;
import ken.vivid.application.port.input.serviceprice.createServicePrice.CreateServicePriceUseCase;
import ken.vivid.application.port.input.serviceprice.updateServicePrice.UpdateServicePriceCommand;
import ken.vivid.application.port.input.serviceprice.updateServicePrice.UpdateServicePriceUseCase;
import ken.vivid.domain.dto.ClothingType;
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
    private final ManageServicePriceStatusUseCase manageServicePriceStatusUseCase;
    private final DeleteServicePriceUseCase deleteServicePriceUseCase;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<ServicePriceDto>> create(@Valid @RequestBody CreateServicePriceRequest request) {
        var price = createServicePriceUseCase.create(new CreateServicePriceCommand(
                request.getClothingType(), request.getService(), request.getPrice()));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Service price created", ServicePriceDto.from(price)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ServicePriceDto>>> getAll(
            @RequestParam(required = false) ClothingType clothingType,
            @RequestParam(defaultValue = "false") boolean activeOnly) {
        var prices = getServicePriceUseCase.getAll(clothingType, activeOnly).stream()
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
        var price = updateServicePriceUseCase.update(new UpdateServicePriceCommand(id, request.getPrice()));
        return ResponseEntity.ok(ApiResponse.success("Service price updated", ServicePriceDto.from(price)));
    }

    @PatchMapping("/{id}/activate")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<ServicePriceDto>> activate(@PathVariable Long id) {
        var price = manageServicePriceStatusUseCase.activate(id);
        return ResponseEntity.ok(ApiResponse.success("Service price activated", ServicePriceDto.from(price)));
    }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<ServicePriceDto>> deactivate(@PathVariable Long id) {
        var price = manageServicePriceStatusUseCase.deactivate(id);
        return ResponseEntity.ok(ApiResponse.success("Service price deactivated", ServicePriceDto.from(price)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        deleteServicePriceUseCase.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Service price deleted"));
    }
}

