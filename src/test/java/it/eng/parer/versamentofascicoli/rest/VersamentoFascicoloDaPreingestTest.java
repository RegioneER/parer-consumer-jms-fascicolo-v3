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

package it.eng.parer.versamentofascicoli.rest;

import it.eng.parer.versamentofascicoli.beans.services.VersamentoService;
import it.eng.parer.versamentofascicoli.dto.VersamentoFascicoloMessage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VersamentoFascicoloDaPreingestTest {

    @Test
    void shouldMapInputParamsAndInvokeService() {
        CapturingVersamentoService versamentoService = new CapturingVersamentoService();
        VersamentoFascicoloDaPreingest endpoint = new VersamentoFascicoloDaPreingest(
                versamentoService);

        String result = endpoint.versaFascicoloDaPreingest(11L, 22L, 33L, "sacer-user",
                "sacer-pass");

        assertEquals(1, versamentoService.calls);
        assertEquals("Done.", result);

        VersamentoFascicoloMessage msg = versamentoService.lastMessage;
        assertEquals(11L, msg.getObjectId());
        assertEquals(22L, msg.getFascicoloId());
        assertEquals(33L, msg.getFascicoloSessionId());
        assertEquals("sacer-user", msg.getUserIdSacer());
        assertEquals("sacer-pass", msg.getPasswordSacer());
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
