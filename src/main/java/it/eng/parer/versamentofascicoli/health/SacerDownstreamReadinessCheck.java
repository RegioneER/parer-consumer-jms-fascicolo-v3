package it.eng.parer.versamentofascicoli.health;

import it.eng.parer.versamentofascicoli.ws.SacerDownstreamStatusTracker;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.HealthCheckResponseBuilder;
import org.eclipse.microprofile.health.Readiness;

@Readiness
@ApplicationScoped
public class SacerDownstreamReadinessCheck implements HealthCheck {

    @Inject
    SacerDownstreamStatusTracker statusTracker;

    @ConfigProperty(name = "parer.fascicolo.sacer.readiness-failure-threshold", defaultValue = "3")
    int readinessFailureThreshold;

    @Override
    public HealthCheckResponse call() {
        int failures = statusTracker.getConsecutiveFailures();
        boolean isReady = failures < Math.max(1, readinessFailureThreshold);

        HealthCheckResponseBuilder builder = HealthCheckResponse.named("sacer-downstream")
                .status(isReady).withData("consecutiveFailures", failures)
                .withData("failureThreshold", readinessFailureThreshold)
                .withData("lastFailureReason", statusTracker.getLastFailureReason());

        if (statusTracker.getLastSuccessAt() != null) {
            builder.withData("lastSuccessAt", statusTracker.getLastSuccessAt().toString());
        }

        if (statusTracker.getLastFailureAt() != null) {
            builder.withData("lastFailureAt", statusTracker.getLastFailureAt().toString());
        }

        return builder.build();
    }
}
