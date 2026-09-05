package com.moovpark.moovparkbackend.services.portal;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/** Small seam that keeps external integration adapters independent of Spring event construction. */
@Component
@RequiredArgsConstructor
public class ApplicationEventPublisherFacade {
    private final ApplicationEventPublisher publisher;
    public void publish(Integer investmentId, PortalNotificationType type) {
        publisher.publishEvent(new PortalNotificationEvent(investmentId, type));
    }
}
