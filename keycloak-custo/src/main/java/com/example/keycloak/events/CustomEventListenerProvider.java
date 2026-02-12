package com.example.keycloak.events;

import org.keycloak.events.Event;
import org.keycloak.events.EventListenerProvider;
import org.keycloak.events.admin.AdminEvent;
import org.jboss.logging.Logger;

/**
 * Example Event Listener that logs all events
 */
public class CustomEventListenerProvider implements EventListenerProvider {

    private static final Logger logger = Logger.getLogger(CustomEventListenerProvider.class);

    @Override
    public void onEvent(Event event) {
        logger.infof("Custom Event Listener: User event - Type: %s, Realm: %s, User: %s, IP: %s",
                event.getType(),
                event.getRealmId(),
                event.getUserId(),
                event.getIpAddress());
    }

    @Override
    public void onEvent(AdminEvent adminEvent, boolean includeRepresentation) {
        logger.infof("Custom Event Listener: Admin event - Operation: %s, Resource: %s, Realm: %s",
                adminEvent.getOperationType(),
                adminEvent.getResourceType(),
                adminEvent.getRealmId());
    }

    @Override
    public void close() {
        // No resources to clean up
    }
}
