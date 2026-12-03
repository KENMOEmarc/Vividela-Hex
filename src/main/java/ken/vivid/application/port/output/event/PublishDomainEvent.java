package ken.vivid.application.port.output.event;

public interface PublishDomainEvent {
    void publish(Object event);
}