package com.cqcnihao.bigx.flowjet.server.messaging;

import com.cqcnihao.bigx.flowjet.common.event.ProcessStatusChangedEvent;
import com.cqcnihao.bigx.flowjet.common.spi.FlowMessageSender;
import org.springframework.context.ApplicationEventPublisher;

/** event-type=default：进程内事件，适合单体接入。 */
public class JetApplicationEventMessageSender implements FlowMessageSender {

    private final ApplicationEventPublisher publisher;

    public JetApplicationEventMessageSender(ApplicationEventPublisher publisher) { this.publisher = publisher; }

    @Override
    public void send(ProcessStatusChangedEvent event) {
        publisher.publishEvent(event);
    }
}
