package it.eng.parer.versamentofascicoli.ws;

import it.eng.parer.versamentofascicoli.exceptions.SacerEndpointUnavailableException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.core.Response;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import javax.net.ssl.SSLException;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ApplicationScoped
public class VersamentoSacerGateway {

    private static final Logger log = LoggerFactory.getLogger(VersamentoSacerGateway.class);

    @Inject
    @RestClient
    VersamentoSacerClient versamentoSacerClient;

    @Inject
    SacerDownstreamStatusTracker statusTracker;

    @ConfigProperty(name = "parer.fascicolo.veramentofascicolosacer.retry.max-attempts", defaultValue = "3")
    int maxAttempts;

    @ConfigProperty(name = "parer.fascicolo.veramentofascicolosacer.retry.delay-millis", defaultValue = "1000")
    long retryDelayMillis;

    @ConfigProperty(name = "quarkus.rest-client.versamento-sacer-client.url", defaultValue = "n/a")
    String endpointUrl;

    public Response versaFascicolo(String versione, String loginname, String password,
            String xmlsip) {
        int attempts = Math.max(1, maxAttempts);

        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                Response response = versamentoSacerClient.versaFascicolo(versione, loginname,
                        password, xmlsip);
                statusTracker.registerSuccess();
                return response;
            } catch (ProcessingException ex) {
                Throwable rootCause = getRootCause(ex);
                String failureMessage = rootCause.getClass().getSimpleName() + ": "
                        + safeMessage(rootCause);
                statusTracker.registerFailure(failureMessage);

                if (attempt == attempts) {
                    throw new SacerEndpointUnavailableException(String.format(
                            "Endpoint Versamento Fascicolo SACER non raggiungibile dopo %d tentativi verso %s (%s)",
                            attempts, endpointUrl, failureMessage), ex);
                }

                log.warn(
                        "Tentativo {}/{} verso endpoint Versamento Fascicolo SACER {} fallito: {}. Nuovo tentativo tra {} ms.",
                        attempt, attempts, endpointUrl, failureMessage, retryDelayMillis);
                sleepRetryDelay();
            }
        }

        throw new SacerEndpointUnavailableException(
                "Impossibile completare la chiamata a Versamento Fascicolo SACER per errore non previsto.");
    }

    private void sleepRetryDelay() {
        if (retryDelayMillis <= 0) {
            return;
        }
        try {
            Thread.sleep(retryDelayMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SacerEndpointUnavailableException("Retry interrotto da thread interruption.",
                    e);
        }
    }

    private boolean isTransientEndpointFailure(ProcessingException ex) {
        Throwable rootCause = getRootCause(ex);
        return rootCause instanceof ConnectException || rootCause instanceof UnknownHostException
                || rootCause instanceof SocketTimeoutException
                || rootCause instanceof NoRouteToHostException || rootCause instanceof SSLException
                || rootCause instanceof SocketException;
    }

    private Throwable getRootCause(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current;
    }

    private String safeMessage(Throwable throwable) {
        return throwable.getMessage() == null || throwable.getMessage().isBlank() ? "n/a"
                : throwable.getMessage();
    }
}
