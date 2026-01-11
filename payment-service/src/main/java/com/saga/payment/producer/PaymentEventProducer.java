package com.saga.payment.producer;

import com.saga.common.events.PaymentProcessedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${kafka.topic.payment.processed}")
    private String paymentProcessedTopic;

    public void produce(final PaymentProcessedEvent processedEvent) {
        try {
            kafkaTemplate.send(paymentProcessedTopic, processedEvent);
            log.info("Published PaymentProcessedEvent for order: {}, status: {} to topic: {}",
                    processedEvent.getOrderId(), processedEvent.getStatus(), paymentProcessedTopic);
        } catch (Exception e) {
            log.error("Failed to publish PaymentProcessedEvent for order: {}",
                    processedEvent.getOrderId(), e);
            throw new RuntimeException("Failed to publish PaymentProcessedEvent", e);
        }
    }
}
