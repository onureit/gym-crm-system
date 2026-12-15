package kz.olzhas.workload;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class WorkloadEventListener {
    private final WorkloadClient workloadClient;

    public WorkloadEventListener(WorkloadClient workloadClient) {
        this.workloadClient = workloadClient;
    }

    @TransactionalEventListener
    public void onWorkloadChange(TrainerWorkloadRequest request) {
        workloadClient.send(request);
    }
}
