/*
 * Engineering Ingegneria Informatica S.p.A.
 *
 * Copyright (C) 2023 Regione Emilia-Romagna <p/> This program is free software: you can
 * redistribute it and/or modify it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the License, or (at your option)
 * any later version. <p/> This program is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A
 * PARTICULAR PURPOSE. See the GNU Affero General Public License for more details. <p/> You should
 * have received a copy of the GNU Affero General Public License along with this program. If not,
 * see <https://www.gnu.org/licenses/>.
 */

package it.eng.parer.versamentofascicoli.consumer;

import it.eng.parer.versamentofascicoli.beans.services.VersamentoService;
import it.eng.parer.versamentofascicoli.dto.VersamentoFascicoloMessage;
import jakarta.jms.JMSException;
import jakarta.jms.Message;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class ProducerCodaVersFascicoliQueueConsumerTest {

    @Test
    void shouldDeserializeMessageAndAcknowledge() throws Exception {
        CapturingVersamentoService versamentoService = new CapturingVersamentoService();
        AtomicInteger ackCounter = new AtomicInteger(0);
        Message message = newMessage("""
                {
                  "objectId": 100,
                  "fascicoloId": 200,
                  "fascicoloSessionId": 300,
                  "userIdSacer": "user",
                  "passwordSacer": "pwd"
                }
                """, ackCounter);

        ProducerCodaVersFascicoliQueueConsumer consumer = new ProducerCodaVersFascicoliQueueConsumer(
                null, versamentoService);

        invokeProcessMessage(consumer, message);

        assertEquals(1, ackCounter.get());
        assertEquals(1, versamentoService.calls);

        VersamentoFascicoloMessage value = versamentoService.lastMessage;
        assertEquals(100L, value.getObjectId());
        assertEquals(200L, value.getFascicoloId());
        assertEquals(300L, value.getFascicoloSessionId());
    }

    @Test
    void shouldAcknowledgeMalformedMessageWithoutInvokingService() {
        CapturingVersamentoService versamentoService = new CapturingVersamentoService();
        AtomicInteger ackCounter = new AtomicInteger(0);
        Message message = newMessage("{malformed-json}", ackCounter);

        ProducerCodaVersFascicoliQueueConsumer consumer = new ProducerCodaVersFascicoliQueueConsumer(
                null, versamentoService);

        assertDoesNotThrow(() -> invokeProcessMessage(consumer, message));

        assertEquals(1, ackCounter.get());
        assertEquals(0, versamentoService.calls);
    }

    private static Message newMessage(String body, AtomicInteger ackCounter) {
        InvocationHandler handler = (proxy, method, args) -> {
            String methodName = method.getName();
            return switch (methodName) {
            case "getBody" -> body;
            case "acknowledge" -> {
                ackCounter.incrementAndGet();
                yield null;
            }
            case "isBodyAssignableTo" -> true;
            default -> defaultValue(method.getReturnType());
            };
        };

        return (Message) Proxy.newProxyInstance(Message.class.getClassLoader(),
                new Class[] {
                        Message.class },
                handler);
    }

    private static Object defaultValue(Class<?> returnType) {
        if (!returnType.isPrimitive()) {
            return null;
        }
        if (boolean.class.equals(returnType)) {
            return false;
        }
        if (char.class.equals(returnType)) {
            return '\0';
        }
        return 0;
    }

    private static void invokeProcessMessage(ProducerCodaVersFascicoliQueueConsumer consumer,
            Message message) throws NoSuchMethodException, IllegalAccessException,
            InvocationTargetException, JMSException {
        Method method = ProducerCodaVersFascicoliQueueConsumer.class
                .getDeclaredMethod("processMessage", Message.class);
        method.setAccessible(true);
        try {
            method.invoke(consumer, message);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof JMSException) {
                throw (JMSException) e.getCause();
            }
            throw e;
        }
    }

    private static class CapturingVersamentoService extends VersamentoService {
        private VersamentoFascicoloMessage lastMessage;
        private int calls;

        @Override
        public void handleVersamentoMessage(VersamentoFascicoloMessage message) {
            this.lastMessage = message;
            this.calls++;
        }
    }
}
