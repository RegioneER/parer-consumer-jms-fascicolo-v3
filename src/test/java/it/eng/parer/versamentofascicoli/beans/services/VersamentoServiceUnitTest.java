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

package it.eng.parer.versamentofascicoli.beans.services;

import it.eng.parer.versamentofascicoli.Constants;
import it.eng.parer.versamentofascicoli.dao.SacerPingDao;
import it.eng.parer.versamentofascicoli.dto.VersamentoFascicoloMessage;
import it.eng.parer.versamentofascicoli.exceptions.VersamentoServiceException;
import it.eng.parer.versamentofascicoli.jpa.entities.sacerping.PigFascicoloObject;
import it.eng.parer.versamentofascicoli.jpa.entities.sacerping.PigFascicoloSessione;
import it.eng.parer.versamentofascicoli.jpa.entities.sacerping.PigObject;
import it.eng.parer.versamentofascicoli.jpa.entities.sacerping.PigSessioneIngest;
import it.eng.parer.versamentofascicoli.jpa.entities.sacerping.PigVers;
import it.eng.parer.versamentofascicoli.ws.VersamentoSacerGateway;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VersamentoServiceUnitTest {

    @Test
    void shouldSkipWhenFascicoloIsNotInCodaVersamento() {
        FakeSacerPingDao dao = new FakeSacerPingDao();
        FakeVersamentoSacerGateway client = new FakeVersamentoSacerGateway();
        VersamentoService service = serviceWith(dao, client);

        dao.fascicoloObject
                .setTiStatoFascicoloObject(Constants.StatoFascicoloObject.VERSATA_OK.name());
        dao.fascicoloSessione
                .setTiStatoFascicoloSessione(Constants.StatoFascicoloSessione.IN_CODA_VERS.name());

        service.handleVersamentoMessage(message());

        assertEquals(0, client.calls);
        assertFalse(dao.aggiornaCalled);
        assertFalse(dao.flushCalled);
    }

    @Test
    void shouldHandleTimeoutAndIncrementTimeoutCounter() {
        FakeSacerPingDao dao = new FakeSacerPingDao();
        FakeVersamentoSacerGateway client = new FakeVersamentoSacerGateway();
        client.throwTimeout = true;

        VersamentoService service = serviceWith(dao, client);

        service.handleVersamentoMessage(message());

        assertEquals(Constants.StatoFascicoloObject.VERSATA_TIMEOUT.name(),
                dao.fascicoloObject.getTiStatoFascicoloObject());
        assertEquals(Constants.StatoFascicoloSessione.VERSATA_TIMEOUT.name(),
                dao.fascicoloSessione.getTiStatoFascicoloSessione());
        assertNotNull(dao.fascicoloObject.getDtStato());
        assertNotNull(dao.fascicoloSessione.getDtStato());

        assertTrue(dao.aggiornaCalled);
        assertTrue(dao.incrementaTimeout);
        assertFalse(dao.incrementaOk);
        assertFalse(dao.incrementaErrore);
        assertTrue(dao.flushCalled);
    }

    @Test
    void shouldThrowVersamentoServiceExceptionWhenXmlIsInvalid() {
        FakeSacerPingDao dao = new FakeSacerPingDao();
        FakeVersamentoSacerGateway client = new FakeVersamentoSacerGateway();
        client.xmlResponse = "<xml-not-valid>";

        VersamentoService service = serviceWith(dao, client);

        assertThrows(VersamentoServiceException.class,
                () -> service.handleVersamentoMessage(message()));
        assertFalse(dao.aggiornaCalled);
        assertFalse(dao.flushCalled);
    }

    @Test
    void shouldSetPositiveStatesViaHandlePositivoWarning() throws Exception {
        VersamentoService service = new VersamentoService();
        PigFascicoloObject fascicoloObject = new PigFascicoloObject();
        PigFascicoloSessione fascicoloSessione = new PigFascicoloSessione();

        invokePrivate(service, "handlePositivoWarning",
                new Class[] {
                        PigFascicoloObject.class, PigFascicoloSessione.class },
                fascicoloObject, fascicoloSessione);

        assertEquals(Constants.StatoFascicoloObject.VERSATA_OK.name(),
                fascicoloObject.getTiStatoFascicoloObject());
        assertEquals(Constants.StatoFascicoloSessione.VERSATA_OK.name(),
                fascicoloSessione.getTiStatoFascicoloSessione());
        assertNotNull(fascicoloObject.getDtStato());
        assertNotNull(fascicoloSessione.getDtStato());
    }

    @Test
    void shouldSetNegativeStatesAndErrorsViaHandleNegativo() throws Exception {
        VersamentoService service = new VersamentoService();
        PigFascicoloObject fascicoloObject = new PigFascicoloObject();
        PigFascicoloSessione fascicoloSessione = new PigFascicoloSessione();

        invokePrivate(service, "handleNegativo", new Class[] {
                PigFascicoloObject.class,
                PigFascicoloSessione.class, String.class, String.class }, fascicoloObject,
                fascicoloSessione, "ERR-CODE", "ERR-MSG");

        assertEquals(Constants.StatoFascicoloObject.VERSATA_ERR.name(),
                fascicoloObject.getTiStatoFascicoloObject());
        assertEquals(Constants.StatoFascicoloSessione.VERSATA_ERR.name(),
                fascicoloSessione.getTiStatoFascicoloSessione());
        assertEquals("ERR-CODE", fascicoloObject.getCdErrSacer());
        assertEquals("ERR-CODE", fascicoloSessione.getCdErrSacer());
        assertEquals("ERR-MSG", fascicoloObject.getDlErrSacer());
        assertEquals("ERR-MSG", fascicoloSessione.getDlErrSacer());
        assertNotNull(fascicoloObject.getDtStato());
        assertNotNull(fascicoloSessione.getDtStato());
    }

    @Test
    void shouldCloseSessionAsRecoverableWhenTimeoutAtCompletion() {
        FakeSacerPingDao dao = new FakeSacerPingDao();
        FakeVersamentoSacerGateway client = new FakeVersamentoSacerGateway();
        client.throwTimeout = true;

        dao.updatedSession.setNiFascicoliVers(BigDecimal.ONE);
        dao.updatedSession.setNiFascicoliDaVers(BigDecimal.ONE);
        dao.updatedSession.setNiFascicoliVersOk(BigDecimal.ZERO);
        dao.updatedSession.setNiFascicoliVersTimeout(BigDecimal.ONE);

        VersamentoService service = serviceWith(dao, client);
        service.handleVersamentoMessage(message());

        assertEquals(Constants.StatoSessioneIngest.CHIUSO_ERR_RECUPERABILE.name(),
                dao.updatedSession.getTiStato());
        assertEquals(Constants.PING_CONSCODA_002, dao.updatedSession.getCdErr());
        assertEquals(Constants.PING_CONSCODA_002_MSG, dao.updatedSession.getDlErr());
        assertEquals(Constants.StatoOggetto.CHIUSO_ERR_RECUPERABILE.name(),
                dao.object.getTiStatoObject());
        assertEquals(Constants.StatoSessioneIngest.CHIUSO_ERR_RECUPERABILE.name(),
                dao.createdStatoSessione);
        assertEquals(Constants.DB_FALSE, dao.updatedSession.getFlSesErrVerif());
    }

    @Test
    void shouldCloseSessionAsErrVersWhenNoTimeoutAndNoErr666() {
        FakeSacerPingDao dao = new FakeSacerPingDao();
        FakeVersamentoSacerGateway client = new FakeVersamentoSacerGateway();
        client.xmlResponse = NEGATIVE_ESITO_XML;

        dao.updatedSession.setNiFascicoliVers(BigDecimal.ONE);
        dao.updatedSession.setNiFascicoliDaVers(BigDecimal.ONE);
        dao.updatedSession.setNiFascicoliVersOk(BigDecimal.ZERO);
        dao.updatedSession.setNiFascicoliVersTimeout(BigDecimal.ZERO);
        dao.duplicatiCount = 0L;
        dao.err666Count = 0L;
        dao.err666pCount = 0L;

        VersamentoService service = serviceWith(dao, client);
        service.handleVersamentoMessage(message());

        assertEquals(Constants.StatoSessioneIngest.CHIUSO_ERR_VERS.name(),
                dao.updatedSession.getTiStato());
        assertEquals(Constants.PING_CONSCODA_001, dao.updatedSession.getCdErr());
        assertEquals(Constants.PING_CONSCODA_001_MSG, dao.updatedSession.getDlErr());
        assertEquals(Constants.StatoOggetto.CHIUSO_ERR_VERS.name(), dao.object.getTiStatoObject());
        assertEquals(Constants.StatoOggetto.CHIUSO_ERR_VERS.name(), dao.createdStatoSessione);
        assertEquals(Constants.DB_FALSE, dao.updatedSession.getFlSesErrVerif());
    }

    @Test
    void shouldCloseSessionAsOkAndDeleteObjectDir() {
        FakeSacerPingDao dao = new FakeSacerPingDao();
        FakeVersamentoSacerGateway client = new FakeVersamentoSacerGateway();
        SpyVersamentoService service = new SpyVersamentoService();

        dao.updatedSession.setNiFascicoliVers(BigDecimal.ONE);
        dao.updatedSession.setNiFascicoliDaVers(BigDecimal.ONE);
        dao.updatedSession.setNiFascicoliVersOk(BigDecimal.ONE);
        dao.updatedSession.setNiFascicoliVersTimeout(BigDecimal.ZERO);

        serviceWith(service, dao, client);
        service.handleVersamentoMessage(message());

        assertEquals(Constants.StatoSessioneIngest.CHIUSO_OK.name(),
                dao.updatedSession.getTiStato());
        assertEquals(Constants.StatoOggetto.CHIUSO_OK.name(), dao.object.getTiStatoObject());
        assertNotNull(dao.updatedSession.getDtChiusura());
        assertEquals(Constants.StatoSessioneIngest.CHIUSO_OK.name(), dao.createdStatoSessione);
        assertTrue(service.deleteDirCalled);
    }

    @Test
    void shouldCloseSessionAsOkWhenDuplicatedErrorsAreOnlyFailures() {
        FakeSacerPingDao dao = new FakeSacerPingDao();
        FakeVersamentoSacerGateway client = new FakeVersamentoSacerGateway();
        client.xmlResponse = NEGATIVE_ESITO_XML;
        SpyVersamentoService service = new SpyVersamentoService();

        dao.updatedSession.setNiFascicoliVers(BigDecimal.ONE);
        dao.updatedSession.setNiFascicoliDaVers(BigDecimal.ONE);
        dao.updatedSession.setNiFascicoliVersOk(BigDecimal.ZERO);
        dao.updatedSession.setNiFascicoliVersTimeout(BigDecimal.ZERO);
        dao.duplicatiCount = 1L;

        serviceWith(service, dao, client);
        service.handleVersamentoMessage(message());

        assertEquals(Constants.StatoSessioneIngest.CHIUSO_OK.name(),
                dao.updatedSession.getTiStato());
        assertEquals(Constants.StatoOggetto.CHIUSO_OK.name(), dao.object.getTiStatoObject());
        assertEquals(Constants.StatoSessioneIngest.CHIUSO_OK.name(), dao.createdStatoSessione);
        assertTrue(service.deleteDirCalled);
    }

    @Test
    void shouldCloseSessionAsRecoverableWhenErr666IsPresent() {
        FakeSacerPingDao dao = new FakeSacerPingDao();
        FakeVersamentoSacerGateway client = new FakeVersamentoSacerGateway();
        client.xmlResponse = NEGATIVE_ESITO_XML;

        dao.updatedSession.setNiFascicoliVers(BigDecimal.ONE);
        dao.updatedSession.setNiFascicoliDaVers(BigDecimal.ONE);
        dao.updatedSession.setNiFascicoliVersOk(BigDecimal.ZERO);
        dao.updatedSession.setNiFascicoliVersTimeout(BigDecimal.ZERO);
        dao.err666Count = 1L;

        VersamentoService service = serviceWith(dao, client);
        service.handleVersamentoMessage(message());

        assertEquals(Constants.StatoSessioneIngest.CHIUSO_ERR_RECUPERABILE.name(),
                dao.updatedSession.getTiStato());
        assertEquals(Constants.StatoOggetto.CHIUSO_ERR_RECUPERABILE.name(),
                dao.object.getTiStatoObject());
        assertEquals(Constants.PING_CONSCODA_002, dao.updatedSession.getCdErr());
    }

    @Test
    void shouldDeleteDirectoryWhenDeleteDirReceivesRealDirectory() throws IOException {
        Path root = Files.createTempDirectory("vs-test-");
        Files.createDirectories(root.resolve("ftp/subdir"));
        Files.writeString(root.resolve("ftp/subdir/file.txt"), "payload");

        VersamentoService service = new VersamentoService();
        service.deleteDir("[test]", root.toString() + "/", "ftp/", "subdir");

        assertFalse(Files.exists(root.resolve("ftp/subdir")));
        Files.deleteIfExists(root.resolve("ftp"));
        Files.deleteIfExists(root);
    }

    @Test
    void shouldNotDeleteWhenDeleteDirReceivesAFile() throws IOException {
        Path root = Files.createTempDirectory("vs-test-");
        Path file = root.resolve("single.txt");
        Files.writeString(file, "payload");

        VersamentoService service = new VersamentoService();
        service.deleteDir("[test]", root.toString() + "/", "", "single.txt");

        assertTrue(Files.exists(file));
        Files.deleteIfExists(file);
        Files.deleteIfExists(root);
    }

    private static final String NEGATIVE_ESITO_XML = """
            <EsitoVersamentoFascicolo>
              <VersioneEsitoVersamentoFascicolo>1.0</VersioneEsitoVersamentoFascicolo>
              <VersioneIndiceSIPFascicolo>1.0</VersioneIndiceSIPFascicolo>
              <DataEsitoVersamentoFascicolo>2026-04-30T00:00:00</DataEsitoVersamentoFascicolo>
              <EsitoVersamentoNegativo>
                <EsitoGenerale>
                  <CodiceEsito>NEGATIVO</CodiceEsito>
                  <CodiceErrore>ERR-NEG</CodiceErrore>
                  <MessaggioErrore>negativo</MessaggioErrore>
                </EsitoGenerale>
              </EsitoVersamentoNegativo>
            </EsitoVersamentoFascicolo>
            """;

    private static VersamentoService serviceWith(FakeSacerPingDao dao,
            FakeVersamentoSacerGateway client) {
        VersamentoService service = new VersamentoService();
        return serviceWith(service, dao, client);
    }

    private static VersamentoService serviceWith(VersamentoService service, FakeSacerPingDao dao,
            FakeVersamentoSacerGateway client) {
        service.sacerPingDao = dao;
        service.versamentoSacerGateway = client;
        service.rootDir = "/tmp";
        return service;
    }

    private static VersamentoFascicoloMessage message() {
        VersamentoFascicoloMessage msg = new VersamentoFascicoloMessage();
        msg.setObjectId(101L);
        msg.setFascicoloId(202L);
        msg.setFascicoloSessionId(303L);
        msg.setUserIdSacer("test-user");
        msg.setPasswordSacer("test-pass");
        return msg;
    }

    private static void invokePrivate(Object target, String methodName,
            Class<?>[] parameterTypes, Object... args) throws Exception {
        Method method = target.getClass().getDeclaredMethod(methodName, parameterTypes);
        method.setAccessible(true);
        method.invoke(target, args);
    }

    private static class FakeVersamentoSacerGateway extends VersamentoSacerGateway {
        private int calls;
        private boolean throwTimeout;
        private String xmlResponse = "<EsitoVersamentoFascicolo></EsitoVersamentoFascicolo>";

        @Override
        public Response versaFascicolo(String versione, String loginname, String password,
                String xmlsip) {
            calls++;
            if (throwTimeout) {
                throw new ProcessingException("timeout");
            }
            return Response.ok(new ByteArrayInputStream(
                    xmlResponse.getBytes(StandardCharsets.ISO_8859_1))).build();
        }
    }

    private static class FakeSacerPingDao extends SacerPingDao {
        private final PigObject object = new PigObject();
        private final PigFascicoloObject fascicoloObject = new PigFascicoloObject();
        private final PigFascicoloSessione fascicoloSessione = new PigFascicoloSessione();
        private final PigSessioneIngest updatedSession = new PigSessioneIngest();

        private boolean aggiornaCalled;
        private boolean incrementaOk;
        private boolean incrementaErrore;
        private boolean incrementaTimeout;
        private boolean flushCalled;
        private String createdStatoSessione;
        private long duplicatiCount;
        private long err666Count;
        private long err666pCount;

        private FakeSacerPingDao() {
            super(null, null);
            object.setIdObject(101L);
            object.setIdLastSessioneIngest(BigDecimal.valueOf(999L));
            object.setCdKeyObject("obj-101");
            PigVers vers = new PigVers();
            vers.setDsPathInputFtp("/input/");
            object.setPigVer(vers);
            fascicoloObject.setIdFascicoloObject(202L);
            fascicoloObject
                    .setTiStatoFascicoloObject(Constants.StatoFascicoloObject.IN_CODA_VERS.name());
            fascicoloSessione.setIdFascicoloSessione(303L);
            fascicoloSessione.setTiStatoFascicoloSessione(
                    Constants.StatoFascicoloSessione.IN_CODA_VERS.name());

            updatedSession.setNiFascicoliVers(BigDecimal.ONE);
            updatedSession.setNiFascicoliDaVers(BigDecimal.TEN);
            updatedSession.setNiFascicoliVersErr(BigDecimal.ZERO);
            updatedSession.setNiFascicoliVersOk(BigDecimal.ONE);
            updatedSession.setNiFascicoliVersTimeout(BigDecimal.ZERO);
        }

        @Override
        public <T> T findWithLockExtended(Class<T> entityClass, Long id) {
            if (PigObject.class.equals(entityClass)) {
                return entityClass.cast(object);
            }
            if (PigFascicoloSessione.class.equals(entityClass)) {
                return entityClass.cast(fascicoloSessione);
            }
            return null;
        }

        @Override
        public PigFascicoloObject findLockPigFascicoloObjectById(Long fascicoloId) {
            return fascicoloObject;
        }

        @Override
        public String getXmlVersamentoFascicolo(Long idFascicolo) {
            return "<xml/>";
        }

        @Override
        public PigSessioneIngest aggiornaContatoriFascicoli(long idSessioneIngest,
                boolean incrementaVersatiOk, boolean incrementaVersatiErrore,
                boolean incrementaVersatiTimeout) {
            this.aggiornaCalled = true;
            this.incrementaOk = incrementaVersatiOk;
            this.incrementaErrore = incrementaVersatiErrore;
            this.incrementaTimeout = incrementaVersatiTimeout;
            if (incrementaVersatiTimeout) {
                updatedSession.setNiFascicoliVersTimeout(BigDecimal.ONE);
            }
            return updatedSession;
        }

        @Override
        public Long countFascicoliInPigObject(PigObject object, String state, String errCode) {
            if (Constants.FASC_001_001.equals(errCode)) {
                return duplicatiCount;
            }
            if (Constants.ERR_666.equals(errCode)) {
                return err666Count;
            }
            if (Constants.ERR_666P.equals(errCode)) {
                return err666pCount;
            }
            return 0L;
        }

        @Override
        public void creaStatoSessione(PigSessioneIngest pigSessioneIngest, String statoSessione,
                java.time.LocalDateTime dtRegStato) {
            this.createdStatoSessione = statoSessione;
        }

        @Override
        public void flushChanges() {
            this.flushCalled = true;
        }
    }

    private static class SpyVersamentoService extends VersamentoService {
        private boolean deleteDirCalled;

        @Override
        public void deleteDir(String logHeader, String rootDir, String ftpPath, String ftpDir) {
            this.deleteDirCalled = true;
        }
    }
}
