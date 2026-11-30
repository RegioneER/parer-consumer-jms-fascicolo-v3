package it.eng.parer.versamentofascicoli.rest;

import io.quarkus.test.junit.QuarkusTestProfile;

import java.util.Map;

public class RequiredConfigurationTestProfile implements QuarkusTestProfile {

    @Override
    public Map<String, String> getConfigOverrides() {
        return Map.of(
                // Required by your app config
                "parer.jms.bridge.target-connection.url", "tcp://localhost:61616",
                "parer.jms.bridge.target-connection.username", "test",
                "parer.jms.bridge.target-connection.password", "test",

                // Ensure Artemis extension has an explicit broker URL
                "quarkus.artemis.url", "tcp://localhost:61616");
    }
}