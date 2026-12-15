package kz.olzhas.workload;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class WorkloadEventListener {
    private final WorkloadMessageProducer producer;

    public WorkloadEventListener(WorkloadMessageProducer producer) {
        this.producer = producer;
    }

    @TransactionalEventListener
    public void onWorkloadChange(TrainerWorkloadMessage message) {
        producer.send(message);
    }
}
