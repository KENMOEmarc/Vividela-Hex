package ken.vivid.adapter.input.web;

import ken.vivid.application.port.input.serviceprice.DeleteServicePriceUseCase;
import ken.vivid.application.port.input.serviceprice.GetServicePriceUseCase;
import ken.vivid.application.port.input.serviceprice.ManageServicePriceStatusUseCase;
import ken.vivid.application.port.input.serviceprice.createServicePrice.CreateServicePriceCommand;
import ken.vivid.application.port.input.serviceprice.createServicePrice.CreateServicePriceUseCase;
import ken.vivid.application.port.input.serviceprice.updateServicePrice.UpdateServicePriceUseCase;
import ken.vivid.domain.dto.ClothingType;
import ken.vivid.domain.dto.ServiceType;
import ken.vivid.domain.entities.article.ServicePrice;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ServicePriceController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.REGEX,
                pattern = "ken\\.vivid\\.adapter\\.input\\.web\\.security\\..*"),
        excludeAutoConfiguration = SecurityAutoConfiguration.class)
@Import({GlobalExceptionHandler.class, ServicePriceControllerTest.MethodSecurityConfiguration.class})
class ServicePriceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CreateServicePriceUseCase createServicePriceUseCase;
    @MockBean
    private GetServicePriceUseCase getServicePriceUseCase;
    @MockBean
    private UpdateServicePriceUseCase updateServicePriceUseCase;
    @MockBean
    private ManageServicePriceStatusUseCase manageServicePriceStatusUseCase;
    @MockBean
    private DeleteServicePriceUseCase deleteServicePriceUseCase;

    @Test
    @WithMockUser(roles = "EMPLOYEE")
    void employeeCannotCreateServicePrice() throws Exception {
        mockMvc.perform(post("/service-prices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clothingType":"SHIRT","service":"WASH","price":500}
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(createServicePriceUseCase);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void rejectsUnknownEnumValueAsBadRequest() throws Exception {
        mockMvc.perform(post("/service-prices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clothingType":"UNKNOWN","service":"WASH","price":500}
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(createServicePriceUseCase);
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void acceptsEnumBasedCreateRequest() throws Exception {
        ServicePrice price = ServicePrice.restore(1L, ClothingType.SHIRT, ServiceType.WASH,
                new BigDecimal("500.00"), true, Instant.parse("2026-01-01T00:00:00Z"));
        given(createServicePriceUseCase.create(any(CreateServicePriceCommand.class))).willReturn(price);

        mockMvc.perform(post("/service-prices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clothingType":"SHIRT","service":"WASH","price":500,"active":true}
                                """))
                .andExpect(status().isCreated());

        verify(createServicePriceUseCase).create(any(CreateServicePriceCommand.class));
    }

    @EnableMethodSecurity
    static class MethodSecurityConfiguration {
    }
}