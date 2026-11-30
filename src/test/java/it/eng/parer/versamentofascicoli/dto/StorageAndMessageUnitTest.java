package it.eng.parer.versamentofascicoli.dto;

import org.junit.jupiter.api.Test;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StorageAndMessageUnitTest {

    @Test
    void shouldExposeMessageFieldsAndToString() {
        VersamentoFascicoloMessage msg = new VersamentoFascicoloMessage();
        msg.setObjectId(1L);
        msg.setSessionId(2L);
        msg.setFascicoloId(3L);
        msg.setFascicoloSessionId(4L);
        msg.setAaFascicoloSacer(2026);
        msg.setCdKeyFascicoloSacer("KF");
        msg.setUrlServVersamento("http://svc");
        msg.setUserIdSacer("user");
        msg.setPasswordSacer("pwd");

        assertEquals(1L, msg.getObjectId());
        assertEquals(2L, msg.getSessionId());
        assertEquals(3L, msg.getFascicoloId());
        assertEquals(4L, msg.getFascicoloSessionId());
        assertEquals(2026, msg.getAaFascicoloSacer());
        assertEquals("KF", msg.getCdKeyFascicoloSacer());
        assertEquals("http://svc", msg.getUrlServVersamento());
        assertEquals("user", msg.getUserIdSacer());
        assertEquals("pwd", msg.getPasswordSacer());
        assertTrue(msg.toString().contains("objctId=1"));
    }

    @Test
    void shouldUseBackendStorageDefaultMethods() {
        BackendStorage osBackend = new BackendStorage() {
            @Override
            public STORAGE_TYPE getType() {
                return STORAGE_TYPE.OS;
            }

            @Override
            public String getBackendName() {
                return "os";
            }

            @Override
            public Long getBackendId() {
                return 1L;
            }
        };

        BackendStorage fileBackend = new BackendStorage() {
            @Override
            public STORAGE_TYPE getType() {
                return STORAGE_TYPE.FILE;
            }

            @Override
            public String getBackendName() {
                return "file";
            }

            @Override
            public Long getBackendId() {
                return 2L;
            }
        };

        assertTrue(osBackend.isObjectStorage());
        assertTrue(fileBackend.isFile());
    }

    @Test
    void shouldDefaultObjectStorageBackendTypeToOs() {
        ObjectStorageBackend backend = new ObjectStorageBackend() {
            @Override
            public URI getAddress() {
                return URI.create("http://localhost");
            }

            @Override
            public String getBucket() {
                return "b";
            }

            @Override
            public String getAccessKeyId() {
                return "a";
            }

            @Override
            public String getSecretKey() {
                return "s";
            }

            @Override
            public String getBackendName() {
                return "backend";
            }

            @Override
            public Long getBackendId() {
                return 9L;
            }
        };

        assertEquals(BackendStorage.STORAGE_TYPE.OS, backend.getType());
    }
}
