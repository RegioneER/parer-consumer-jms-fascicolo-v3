package it.eng.parer.versamentofascicoli.ws;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

@ApplicationScoped
public class SacerDownstreamStatusTracker {

    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private volatile Instant lastSuccessAt;
    private volatile Instant lastFailureAt;
    private volatile String lastFailureReason = "n/a";

    public void registerSuccess() {
        lastSuccessAt = Instant.now();
        consecutiveFailures.set(0);
    }

    public void registerFailure(String failureReason) {
        lastFailureAt = Instant.now();
        lastFailureReason = failureReason == null || failureReason.isBlank() ? "n/a"
                : failureReason;
        consecutiveFailures.incrementAndGet();
    }

    public int getConsecutiveFailures() {
        return consecutiveFailures.get();
    }

    public Instant getLastSuccessAt() {
        return lastSuccessAt;
    }

    public Instant getLastFailureAt() {
        return lastFailureAt;
    }

    public String getLastFailureReason() {
        return lastFailureReason;
    }
}
