package it.eng.parer.versamentofascicoli.exceptions;

public class SacerEndpointUnavailableException extends RuntimeException {

    public SacerEndpointUnavailableException(String message) {
        super(message);
    }

    public SacerEndpointUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
