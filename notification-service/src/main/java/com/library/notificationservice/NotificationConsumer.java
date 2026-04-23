package com.library.notificationservice.consumer;

import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class NotificationConsumer {

    @KafkaListener(topics = "transaction-events", groupId = "notification-group")
    public void handleTransactionEvent(String message) {
        log.info("📬 Transaction event received: {}", message);
        if (message.startsWith("BOOK_BORROWED"))
            handleBorrowNotification(message);
        else if (message.startsWith("BOOK_RETURNED"))
            handleReturnNotification(message);
        else if (message.startsWith("BOOK_OVERDUE"))
            handleOverdueNotification(message);
    }

    @KafkaListener(topics = "book-events", groupId = "notification-group")
    public void handleBookEvent(String message) {
        log.info("📚 Book event received: {}", message);
    }

    private void handleBorrowNotification(String message) {
        log.info("📧 Sending borrow confirmation | {}", message);
    }

    private void handleReturnNotification(String message) {
        log.info("📧 Sending return confirmation | {}", message);
    }

    private void handleOverdueNotification(String message) {
        log.warn("⚠️  Sending overdue fine notification | {}", message);
    }
}