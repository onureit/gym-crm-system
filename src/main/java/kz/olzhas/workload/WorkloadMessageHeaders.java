package kz.olzhas.workload;

/**
 * Kafka header names shared with the trainer workload service; both sides must use the same values.
 */
public final class WorkloadMessageHeaders {
    public static final String TRANSACTION_ID = "transactionId";

    private WorkloadMessageHeaders() {
    }
}
