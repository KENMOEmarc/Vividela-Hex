package ken.vivid.application.port.input.order.ticket;

public interface GenerateOrderTicketUseCase {
    byte[] generate(Long orderId);
}
