package it.eng.parer.versamentofascicoli.jmsbridge.beans.manager;

import it.eng.parer.versamentofascicoli.jmsbridge.beans.config.JmsBridgeConfig;
import it.eng.parer.versamentofascicoli.jmsbridge.beans.config.SourceNodesConfig;
import org.apache.activemq.artemis.jms.bridge.JMSBridge;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JmsBridgeManagerUnitTest {

    @Test
    void shouldCreateRemoteJndiParamsWithAndWithoutXa() throws Exception {
        TestNodeConfig node = new TestNodeConfig("remote-host", 61616, "u", "p");
        JmsBridgeManager manager = new JmsBridgeManager(
                defaultBridgeConfig("DUPLICATES_OK", List.of()),
                new TestSourceNodesConfig(Map.of()), null);

        Hashtable<String, String> noXa = invokeCreateRemoteJndiParams(manager, node, false);
        assertTrue(noXa.containsKey("connectionFactory.ConnectionFactory"));
        assertFalse(noXa.containsKey("connectionFactory.XAConnectionFactory"));
        assertEquals("SRC.Q", noXa.get("queue.sourceQueue"));

        Hashtable<String, String> xa = invokeCreateRemoteJndiParams(manager, node, true);
        assertTrue(xa.containsKey("connectionFactory.ConnectionFactory"));
        assertTrue(xa.containsKey("connectionFactory.XAConnectionFactory"));
        assertEquals("SRC.Q", xa.get("queue.sourceQueue"));
    }

    @Test
    void shouldCreateLocalJndiParamsWithAndWithoutXa() throws Exception {
        JmsBridgeManager manager = new JmsBridgeManager(
                defaultBridgeConfig("DUPLICATES_OK", List.of()),
                new TestSourceNodesConfig(Map.of()), null);

        Hashtable<String, String> noXa = invokeCreateLocalJndiParams(manager, false);
        assertEquals("tcp://target:61616", noXa.get("connectionFactory.ConnectionFactory"));
        assertFalse(noXa.containsKey("connectionFactory.XAConnectionFactory"));
        assertEquals("TGT.Q", noXa.get("queue.targetQueue"));

        Hashtable<String, String> xa = invokeCreateLocalJndiParams(manager, true);
        assertEquals("tcp://target:61616", xa.get("connectionFactory.ConnectionFactory"));
        assertTrue(xa.containsKey("connectionFactory.XAConnectionFactory"));
        assertEquals("TGT.Q", xa.get("queue.targetQueue"));
    }

    @Test
    void shouldReturnEarlyOnStartWhenXaIsRequiredWithoutTransactionManager() throws Exception {
        JmsBridgeManager manager = new JmsBridgeManager(
                defaultBridgeConfig("ONCE_AND_ONLY_ONCE", List.of("node-a")),
                new TestSourceNodesConfig(Map.of("node-a", new TestNodeConfig("h", 1, "u", "p"))),
                null);

        manager.onStart(null);

        assertEquals(0, bridges(manager).size());
    }

    @Test
    void shouldSkipUnknownNodesOnStart() throws Exception {
        JmsBridgeManager manager = new JmsBridgeManager(
                defaultBridgeConfig("DUPLICATES_OK", List.of("missing")),
                new TestSourceNodesConfig(Map.of()), null);

        manager.onStart(null);

        assertEquals(0, bridges(manager).size());
    }

    @Test
    void shouldStopAndClearBridgesOnStop() throws Exception {
        JmsBridgeManager manager = new JmsBridgeManager(
                defaultBridgeConfig("DUPLICATES_OK", List.of()),
                new TestSourceNodesConfig(Map.of()), null);

        AtomicInteger stopCalls = new AtomicInteger(0);
        JMSBridge bridge = (JMSBridge) Proxy.newProxyInstance(JMSBridge.class.getClassLoader(),
                new Class[] {
                        JMSBridge.class },
                (proxy, method, args) -> {
                    String methodName = method.getName();
                    if ("stop".equals(methodName)) {
                        stopCalls.incrementAndGet();
                        return null;
                    }
                    if ("equals".equals(methodName)) {
                        return proxy == args[0];
                    }
                    if ("hashCode".equals(methodName)) {
                        return System.identityHashCode(proxy);
                    }
                    if ("toString".equals(methodName)) {
                        return "test-jms-bridge";
                    }
                    return null;
                });

        bridges(manager).add(bridge);
        bridgeNodeNames(manager).add("node-a");

        manager.onStop(null);

        assertEquals(1, stopCalls.get());
        assertEquals(0, bridges(manager).size());
        assertEquals(0, bridgeNodeNames(manager).size());
    }

    private static TestJmsBridgeConfig defaultBridgeConfig(String qos, List<String> sourceNodes) {
        return new TestJmsBridgeConfig("sourceQueue", "SRC.Q", "targetQueue", "TGT.Q",
                new TestTargetConnection("tcp://target:61616", "tu", "tp"), 5000L, -1, 10, -1L,
                qos, sourceNodes);
    }

    @SuppressWarnings("unchecked")
    private static List<JMSBridge> bridges(JmsBridgeManager manager) throws Exception {
        Field field = JmsBridgeManager.class.getDeclaredField("bridges");
        field.setAccessible(true);
        return (List<JMSBridge>) field.get(manager);
    }

    @SuppressWarnings("unchecked")
    private static List<String> bridgeNodeNames(JmsBridgeManager manager) throws Exception {
        Field field = JmsBridgeManager.class.getDeclaredField("bridgeNodeNames");
        field.setAccessible(true);
        return (List<String>) field.get(manager);
    }

    @SuppressWarnings("unchecked")
    private static Hashtable<String, String> invokeCreateRemoteJndiParams(JmsBridgeManager manager,
            SourceNodesConfig.NodeConfig nodeConfig, boolean useXa) throws Exception {
        Method method = JmsBridgeManager.class.getDeclaredMethod("createRemoteJndiParams",
                SourceNodesConfig.NodeConfig.class, boolean.class);
        method.setAccessible(true);
        return (Hashtable<String, String>) method.invoke(manager, nodeConfig, useXa);
    }

    @SuppressWarnings("unchecked")
    private static Hashtable<String, String> invokeCreateLocalJndiParams(JmsBridgeManager manager,
            boolean useXa) throws Exception {
        Method method = JmsBridgeManager.class.getDeclaredMethod("createLocalJndiParams",
                boolean.class);
        method.setAccessible(true);
        return (Hashtable<String, String>) method.invoke(manager, useXa);
    }

    private record TestNodeConfig(String host, int port, String user,
            String password) implements SourceNodesConfig.NodeConfig {
    }

    private record TestSourceNodesConfig(
            Map<String, SourceNodesConfig.NodeConfig> nodes) implements SourceNodesConfig {
    }

    private record TestTargetConnection(String url, String username,
            String password) implements JmsBridgeConfig.TargetConnection {
    }

    private record TestJmsBridgeConfig(String sourceQueueJndi, String sourceQueuePhysical,
            String targetQueueJndi, String targetQueuePhysical,
            JmsBridgeConfig.TargetConnection targetConnection, long failureRetryInterval,
            int maxRetryAttempts, int maxBatchSize, long maxBatchTime, String qualityOfService,
            List<String> sourceNodes) implements JmsBridgeConfig {
    }
}
