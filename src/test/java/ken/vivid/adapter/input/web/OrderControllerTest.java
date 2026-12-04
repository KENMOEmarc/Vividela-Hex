package ken.vivid.adapter.input.web;

import ken.vivid.application.port.input.order.DeleteOrderUseCase;
import ken.vivid.application.port.input.order.GetOrderUseCase;
import ken.vivid.application.port.input.order.createOrder.CreateOrderUseCase;
import ken.vivid.application.port.input.order.updateOrder.UpdateOrderCommand;
import ken.vivid.application.port.input.order.ticket.GenerateOrderTicketUseCase;
import ken.vivid.application.port.input.order.updateOrder.UpdateOrderUseCase;
import ken.vivid.domain.exception.InvalidRequestException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = OrderController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.REGEX,
                pattern = "ken\\.vivid\\.adapter\\.input\\.web\\.security\\..*"),
        excludeAutoConfiguration = SecurityAutoConfiguration.class)
@Import({GlobalExceptionHandler.class, OrderControllerTest.MethodSecurityConfiguration.class})
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CreateOrderUseCase createOrderUseCase;
    @MockBean
    private GetOrderUseCase getOrderUseCase;
    @MockBean
    private UpdateOrderUseCase updateOrderUseCase;
    @MockBean
    private DeleteOrderUseCase deleteOrderUseCase;
    @MockBean
    private GenerateOrderTicketUseCase generateOrderTicketUseCase;

    @Test
    @WithMockUser(roles = "EMPLOYEE")
    void forwardsOnlyManualFieldsOfAnOrderUpdate() throws Exception {
        given(updateOrderUseCase.update(any(UpdateOrderCommand.class)))
                .willThrow(new InvalidRequestException("rejected by service"));

        mockMvc.perform(put("/orders/3")
                        .principal(authentication("employee", "ROLE_EMPLOYEE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"READY\",\"discountAmount\":5}"))
                .andExpect(status().isBadRequest());

        verify(updateOrderUseCase).update(org.mockito.ArgumentMatchers.argThat(
                command -> command.orderId() == 3L && command.status().name().equals("READY")
                        && command.discountAmount().intValue() == 5));
    }

    @Test
    @WithMockUser(roles = "EMPLOYEE")
    void servesOrderTicketAsPdf() throws Exception {
        given(generateOrderTicketUseCase.generate(3L)).willReturn("%PDF-1.4".getBytes());

        mockMvc.perform(get("/orders/3/ticket"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PDF_VALUE))
                .andExpect(header().string("Content-Disposition", "inline; filename=order-3-ticket.pdf"))
                .andExpect(content().bytes("%PDF-1.4".getBytes()));
    }

    @EnableMethodSecurity
    static class MethodSecurityConfiguration {
    }

    private UsernamePasswordAuthenticationToken authentication(String username, String role) {
        return new UsernamePasswordAuthenticationToken(username, "N/A",
                List.of(new SimpleGrantedAuthority(role)));
    }
}
