package edu.roomshift.api;

import edu.roomshift.api.service.SseNotificationBroker;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class NotificationBrokerTest {
    @Test void aCompletedSubscriberDoesNotBreakDeliveryAfterTheTransactionCommits() {
        SseNotificationBroker broker = new SseNotificationBroker();
        broker.subscribe("coordinator").complete();
        broker.subscribe("coordinator");
        assertDoesNotThrow(() -> broker.pushToUser("coordinator", "Request updated"));
    }
}
