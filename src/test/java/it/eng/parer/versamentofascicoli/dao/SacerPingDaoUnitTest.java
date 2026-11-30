package it.eng.parer.versamentofascicoli.dao;

import it.eng.parer.versamentofascicoli.AwsClient;
import it.eng.parer.versamentofascicoli.Constants;
import it.eng.parer.versamentofascicoli.dto.BackendStorage;
import it.eng.parer.versamentofascicoli.dto.ObjectStorageBackend;
import it.eng.parer.versamentofascicoli.exceptions.AppGenericRuntimeException;
import it.eng.parer.versamentofascicoli.exceptions.ErrorCategory;
import it.eng.parer.versamentofascicoli.exceptions.ObjectStorageException;
import it.eng.parer.versamentofascicoli.jpa.entities.sacerping.DecBackend;
import it.eng.parer.versamentofascicoli.jpa.entities.sacerping.DecConfigObjectStorage;
import it.eng.parer.versamentofascicoli.jpa.entities.sacerping.MonVCalcStatoObjDaTrasf;
import it.eng.parer.versamentofascicoli.jpa.entities.sacerping.PigFascicoloObject;
import it.eng.parer.versamentofascicoli.jpa.entities.sacerping.PigObject;
import it.eng.parer.versamentofascicoli.jpa.entities.sacerping.PigSessioneIngest;
import it.eng.parer.versamentofascicoli.jpa.entities.sacerping.PigStatoSessioneIngest;
import it.eng.parer.versamentofascicoli.jpa.entities.sacerping.PigVers;
import it.eng.parer.versamentofascicoli.jpa.entities.sacerping.PigXmlSacerFascicolo;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PessimisticLockScope;
import jakarta.persistence.Query;
import jakarta.persistence.StoredProcedureQuery;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SacerPingDaoUnitTest {

    @Test
    void shouldFindLockPigFascicoloObjectByIdWithTimeoutProperty() {
        FakeQueryHandler queryHandler = new FakeQueryHandler();
        FakeEntityManagerHandler entityManagerHandler = new FakeEntityManagerHandler();
        PigFascicoloObject expected = new PigFascicoloObject();
        entityManagerHandler.findResult = expected;

        SacerPingDao dao = new SacerPingDao(entityManagerHandler.proxy(),
                new FakeAwsClient().awsClient);

        PigFascicoloObject result = dao.findLockPigFascicoloObjectById(77L);

        assertSame(expected, result);
        assertEquals(PigFascicoloObject.class, entityManagerHandler.lastFindEntityClass);
        assertEquals(77L, entityManagerHandler.lastFindId);
        assertEquals(LockModeType.PESSIMISTIC_WRITE, entityManagerHandler.lastFindLockMode);
        assertEquals(25000,
                entityManagerHandler.lastFindProperties.get(Constants.JPA_PROPERTIES_TIMEOUT));
        assertNull(queryHandler.lastQueryString);
    }

    @Test
    void shouldReadXmlVersamentoFascicoloFromQuery() {
        FakeQueryHandler queryHandler = new FakeQueryHandler();
        PigXmlSacerFascicolo xml = new PigXmlSacerFascicolo();
        xml.setBlXmlSacer("<xml/>");
        queryHandler.singleResult = xml;

        FakeEntityManagerHandler entityManagerHandler = new FakeEntityManagerHandler();
        entityManagerHandler.queryHandler = queryHandler;

        SacerPingDao dao = new SacerPingDao(entityManagerHandler.proxy(),
                new FakeAwsClient().awsClient);

        assertEquals("<xml/>", dao.getXmlVersamentoFascicolo(8L));
        assertTrue(queryHandler.lastQueryString.contains("PigXmlSacerFascicolo"));
        assertEquals(8L, queryHandler.parameters.get("idFascicolo"));
    }

    @Test
    void shouldReturnEntityWhenFindingWithLock() {
        FakeEntityManagerHandler entityManagerHandler = new FakeEntityManagerHandler();
        PigObject object = new PigObject();
        entityManagerHandler.findResult = object;

        SacerPingDao dao = new SacerPingDao(entityManagerHandler.proxy(),
                new FakeAwsClient().awsClient);

        assertSame(object, dao.findWithLock(PigObject.class, 10L));
        assertEquals(PigObject.class, entityManagerHandler.lastFindEntityClass);
        assertEquals(10L, entityManagerHandler.lastFindId);
        assertEquals(LockModeType.PESSIMISTIC_WRITE, entityManagerHandler.lastFindLockMode);
    }

    @Test
    void shouldWrapFindWithLockFailures() {
        FakeEntityManagerHandler entityManagerHandler = new FakeEntityManagerHandler();
        entityManagerHandler.findException = new IllegalStateException("db-error");

        SacerPingDao dao = new SacerPingDao(entityManagerHandler.proxy(),
                new FakeAwsClient().awsClient);

        AppGenericRuntimeException ex = assertThrows(AppGenericRuntimeException.class,
                () -> dao.findWithLock(PigObject.class, 10L));

        assertEquals(ErrorCategory.HIBERNATE, ex.getCategory());
        assertTrue(ex.getMessage().contains("Errore estrazione oggetto"));
        assertSame(entityManagerHandler.findException, ex.getCause());
    }

    @Test
    void shouldUseExtendedLockScopeWhenFindingWithExtendedLock() {
        FakeEntityManagerHandler entityManagerHandler = new FakeEntityManagerHandler();
        PigObject object = new PigObject();
        entityManagerHandler.findResult = object;

        SacerPingDao dao = new SacerPingDao(entityManagerHandler.proxy(),
                new FakeAwsClient().awsClient);

        assertSame(object, dao.findWithLockExtended(PigObject.class, 11L));
        assertEquals(PigObject.class, entityManagerHandler.lastFindEntityClass);
        assertEquals(11L, entityManagerHandler.lastFindId);
        assertEquals(LockModeType.PESSIMISTIC_WRITE, entityManagerHandler.lastFindLockMode);
        assertEquals(PessimisticLockScope.EXTENDED,
                entityManagerHandler.lastFindProperties.get("jakarta.persistence"));
    }

    @Test
    void shouldFlushChanges() {
        FakeEntityManagerHandler entityManagerHandler = new FakeEntityManagerHandler();

        SacerPingDao dao = new SacerPingDao(entityManagerHandler.proxy(),
                new FakeAwsClient().awsClient);
        dao.flushChanges();

        assertTrue(entityManagerHandler.flushCalled);
    }

    @Test
    void shouldNormalizeCountersAfterAggiornaContatoriFascicoli() {
        FakeQueryHandler storedProcedure = new FakeQueryHandler();
        PigSessioneIngest session = new PigSessioneIngest();
        session.setIdSessioneIngest(99L);
        session.setNiFascicoliVers(BigDecimal.TEN);

        FakeEntityManagerHandler entityManagerHandler = new FakeEntityManagerHandler();
        entityManagerHandler.storedProcedureHandler = storedProcedure;
        entityManagerHandler.findResult = session;

        SacerPingDao dao = new SacerPingDao(entityManagerHandler.proxy(),
                new FakeAwsClient().awsClient);

        PigSessioneIngest result = dao.aggiornaContatoriFascicoli(99L, true, false, true);

        assertSame(session, result);
        assertTrue(storedProcedure.executed);
        assertEquals("aggiornaContatoriFascicoli", storedProcedure.lastNamedStoredProcedure);
        assertEquals(99L, storedProcedure.parameters.get("IDSESSIONEINGEST"));
        assertEquals(1, storedProcedure.parameters.get("INCREMENTAVERSATIOK"));
        assertEquals(0, storedProcedure.parameters.get("INCREMENTAVERSATIERRORE"));
        assertEquals(1, storedProcedure.parameters.get("INCREMENTAVERSATITIMEOUT"));
        assertEquals(BigDecimal.ZERO, result.getNiFascicoliVersOk());
        assertEquals(BigDecimal.ZERO, result.getNiFascicoliVersErr());
        assertEquals(BigDecimal.ZERO, result.getNiFascicoliVersTimeout());
        assertSame(session, entityManagerHandler.refreshedEntity);
    }

    @Test
    void shouldCountFascicoliInPigObject() {
        FakeQueryHandler queryHandler = new FakeQueryHandler();
        queryHandler.singleResult = 12L;

        FakeEntityManagerHandler entityManagerHandler = new FakeEntityManagerHandler();
        entityManagerHandler.queryHandler = queryHandler;

        PigObject object = new PigObject();
        object.setIdObject(45L);

        SacerPingDao dao = new SacerPingDao(entityManagerHandler.proxy(),
                new FakeAwsClient().awsClient);

        assertEquals(12L, dao.countFascicoliInPigObject(object, "STATE", "ERR"));
        assertEquals(45L, queryHandler.parameters.get("objId"));
        assertEquals("STATE", queryHandler.parameters.get("state"));
        assertEquals("ERR", queryHandler.parameters.get("errCode"));
    }

    @Test
    void shouldCreateStatoSessioneAndUpdateCurrentStateId() {
        FakeEntityManagerHandler entityManagerHandler = new FakeEntityManagerHandler();
        entityManagerHandler.persistConsumer = entity -> {
            if (entity instanceof PigStatoSessioneIngest stato) {
                stato.setIdStatoSessioneIngest(123L);
            }
        };

        PigVers vers = new PigVers();
        vers.setIdVers(70L);
        PigSessioneIngest sessione = new PigSessioneIngest();
        sessione.setPigVer(vers);

        SacerPingDao dao = new SacerPingDao(entityManagerHandler.proxy(),
                new FakeAwsClient().awsClient);

        dao.creaStatoSessione(sessione, Constants.StatoSessioneIngest.CHIUSO_OK.name(),
                java.time.LocalDateTime.now());

        PigStatoSessioneIngest persisted = assertInstanceOf(PigStatoSessioneIngest.class,
                entityManagerHandler.persistedEntity);
        assertEquals(Constants.StatoSessioneIngest.CHIUSO_OK.name(), persisted.getTiStato());
        assertEquals(70L, persisted.getIdVers());
        assertEquals(BigDecimal.valueOf(123L), sessione.getIdStatoSessioneIngestCor());
    }

    @Test
    void shouldReturnCalculatedParentState() {
        FakeEntityManagerHandler entityManagerHandler = new FakeEntityManagerHandler();
        MonVCalcStatoObjDaTrasf state = new MonVCalcStatoObjDaTrasf();
        state.setTiStatoObjectPadre("CHIUSO_OK");
        entityManagerHandler.findResult = state;

        SacerPingDao dao = new SacerPingDao(entityManagerHandler.proxy(),
                new FakeAwsClient().awsClient);

        assertEquals("CHIUSO_OK", dao.getCalcoloStatoObjDaTrasformare(4L));
    }

    @Test
    void shouldRetrieveSessionByObject() {
        FakeQueryHandler queryHandler = new FakeQueryHandler();
        PigSessioneIngest session = new PigSessioneIngest();
        queryHandler.singleResult = session;

        FakeEntityManagerHandler entityManagerHandler = new FakeEntityManagerHandler();
        entityManagerHandler.queryHandler = queryHandler;

        PigObject object = new PigObject();
        object.setIdObject(9L);

        SacerPingDao dao = new SacerPingDao(entityManagerHandler.proxy(),
                new FakeAwsClient().awsClient);

        assertSame(session, dao.retrieveSessionByObject(object));
        assertEquals(9L, queryHandler.parameters.get("objectId"));
    }

    @Test
    void shouldReturnBackendConfiguration() throws Exception {
        FakeEntityManagerHandler entityManagerHandler = new FakeEntityManagerHandler();
        DecBackend backend = new DecBackend();
        backend.setIdDecBackend(5L);
        backend.setNmBackend("backend-a");
        backend.setNmTipoBackend("OS");
        entityManagerHandler.findResult = backend;

        SacerPingDao dao = new SacerPingDao(entityManagerHandler.proxy(),
                new FakeAwsClient().awsClient);

        BackendStorage result = dao.getBackend(5L);

        assertEquals(BackendStorage.STORAGE_TYPE.OS, result.getType());
        assertEquals("backend-a", result.getBackendName());
        assertEquals(5L, result.getBackendId());
    }

    @Test
    void shouldWrapInvalidBackendType() {
        FakeEntityManagerHandler entityManagerHandler = new FakeEntityManagerHandler();
        DecBackend backend = new DecBackend();
        backend.setIdDecBackend(6L);
        backend.setNmBackend("backend-b");
        backend.setNmTipoBackend("UNKNOWN");
        entityManagerHandler.findResult = backend;

        SacerPingDao dao = new SacerPingDao(entityManagerHandler.proxy(),
                new FakeAwsClient().awsClient);

        ObjectStorageException ex = assertThrows(ObjectStorageException.class,
                () -> dao.getBackend(6L));
        assertTrue(ex.message().contains("Impossibile ottenere le informazioni di backend"));
    }

    @Test
    void shouldReturnObjectStorageConfiguration() throws Exception {
        FakeQueryHandler typedQueryHandler = new FakeQueryHandler();
        typedQueryHandler.resultList = List.of(
                config(Constants.ACCESS_KEY_ID_SYS_PROP, "test.os.access",
                        backend("os-backend", 15L,
                                "http://storage.local")),
                config(Constants.BUCKET, "bucket-a", backend("bucket-backend", 15L,
                        "http://storage.local")),
                config(Constants.SECRET_KEY_SYS_PROP, "test.os.secret", backend("os-backend", 15L,
                        "http://storage.local")));

        FakeEntityManagerHandler entityManagerHandler = new FakeEntityManagerHandler();
        entityManagerHandler.typedQueryHandler = typedQueryHandler;

        System.setProperty("test.os.access", "AKIA-TEST");
        System.setProperty("test.os.secret", "SECRET-TEST");
        try {
            SacerPingDao dao = new SacerPingDao(entityManagerHandler.proxy(),
                    new FakeAwsClient().awsClient);

            ObjectStorageBackend result = dao.getObjectStorageConfiguration("os-backend",
                    Constants.CONF_VERSAMENTO);

            assertEquals("os-backend", result.getBackendName());
            assertEquals(URI.create("http://storage.local"), result.getAddress());
            assertEquals("bucket-a", result.getBucket());
            assertEquals("AKIA-TEST", result.getAccessKeyId());
            assertEquals("SECRET-TEST", result.getSecretKey());
            assertEquals(15L, result.getBackendId());
            assertEquals(DecConfigObjectStorage.class, typedQueryHandler.lastResultType);
            assertEquals(Constants.CONF_VERSAMENTO, typedQueryHandler.parameters.get("tipoUsoOs"));
            assertEquals("os-backend", typedQueryHandler.parameters.get("nomeBackend"));
        } finally {
            System.clearProperty("test.os.access");
            System.clearProperty("test.os.secret");
        }
    }

    @Test
    void shouldOverrideBucketForVersamentoConfiguration() throws Exception {
        FakeQueryHandler typedQueryHandler = new FakeQueryHandler();
        typedQueryHandler.resultList = List.of(
                config(Constants.ACCESS_KEY_ID_SYS_PROP, "test.os.access",
                        backend("os-backend", 18L,
                                "http://storage.local")),
                config(Constants.BUCKET, "ignored-bucket", backend("os-backend", 18L,
                        "http://backup-storage.local")),
                config(Constants.SECRET_KEY_SYS_PROP, "test.os.secret", backend("os-backend", 18L,
                        "http://storage.local")));

        FakeEntityManagerHandler entityManagerHandler = new FakeEntityManagerHandler();
        entityManagerHandler.typedQueryHandler = typedQueryHandler;

        System.setProperty("test.os.access", "AKIA-TEST");
        System.setProperty("test.os.secret", "SECRET-TEST");
        try {
            SacerPingDao dao = new SacerPingDao(entityManagerHandler.proxy(),
                    new FakeAwsClient().awsClient);

            ObjectStorageBackend result = dao.getObjectStorageConfigurationForVersamento(
                    "os-backend",
                    "override-bucket");

            assertEquals("override-bucket", result.getBucket());
            assertEquals("AKIA-TEST", result.getAccessKeyId());
            assertEquals("SECRET-TEST", result.getSecretKey());
        } finally {
            System.clearProperty("test.os.access");
            System.clearProperty("test.os.secret");
        }
    }

    @Test
    void shouldRejectUnknownObjectStorageParameterType() {
        FakeQueryHandler typedQueryHandler = new FakeQueryHandler();
        typedQueryHandler.resultList = List.of(config("UNKNOWN", "value",
                backend("os-backend", 21L, "http://storage.local")));

        FakeEntityManagerHandler entityManagerHandler = new FakeEntityManagerHandler();
        entityManagerHandler.typedQueryHandler = typedQueryHandler;

        SacerPingDao dao = new SacerPingDao(entityManagerHandler.proxy(),
                new FakeAwsClient().awsClient);

        ObjectStorageException ex = assertThrows(ObjectStorageException.class,
                () -> dao.getObjectStorageConfiguration("os-backend", Constants.CONF_VERSAMENTO));
        assertTrue(ex.message().contains("Impossibile stabilire la tipologia del parametro"));
    }

    @Test
    void shouldRejectMissingObjectStorageFields() {
        FakeQueryHandler typedQueryHandler = new FakeQueryHandler();
        typedQueryHandler.resultList = List.of(
                config(Constants.BUCKET, "bucket-a", backend("os-backend", 22L,
                        "http://storage.local")));

        FakeEntityManagerHandler entityManagerHandler = new FakeEntityManagerHandler();
        entityManagerHandler.typedQueryHandler = typedQueryHandler;

        SacerPingDao dao = new SacerPingDao(entityManagerHandler.proxy(),
                new FakeAwsClient().awsClient);

        ObjectStorageException ex = assertThrows(ObjectStorageException.class,
                () -> dao.getObjectStorageConfiguration("os-backend", Constants.CONF_VERSAMENTO));
        assertTrue(ex.message().contains("Impossibile stabilire la tipologia del parametro"));
    }

    @Test
    void shouldDeleteObjectFromOs() throws Exception {
        FakeAwsClient aws = new FakeAwsClient();
        FakeEntityManagerHandler entityManagerHandler = new FakeEntityManagerHandler();
        SacerPingDao dao = new SacerPingDao(entityManagerHandler.proxy(), aws.awsClient);

        ObjectStorageBackend configuration = objectStorageBackend("backend-a", 1L,
                "http://storage.local", "bucket-a", "AK", "SK");

        dao.deleteObjectFromOS(configuration, "object-key");

        assertNotNull(aws.lastAddress);
        assertEquals(URI.create("http://storage.local"), aws.lastAddress);
        assertEquals("AK", aws.lastAccessKey);
        assertEquals("SK", aws.lastSecretKey);
        assertEquals("bucket-a", aws.s3Handler.lastDeleteRequest.bucket());
        assertEquals("object-key", aws.s3Handler.lastDeleteRequest.key());
    }

    @Test
    void shouldWrapS3DeletionErrors() {
        FakeAwsClient aws = new FakeAwsClient();
        aws.s3Handler.deleteException = S3Exception.builder().message("boom").statusCode(500)
                .build();

        SacerPingDao dao = new SacerPingDao(new FakeEntityManagerHandler().proxy(), aws.awsClient);
        ObjectStorageBackend configuration = objectStorageBackend("backend-b", 2L,
                "http://storage-2.local", "bucket-b", "AK2", "SK2");

        ObjectStorageException ex = assertThrows(ObjectStorageException.class,
                () -> dao.deleteObjectFromOS(configuration, "object-key"));
        assertTrue(ex.message().contains("backend-b"));
        assertTrue(ex.message().contains("bucket-b"));
        assertTrue(ex.message().contains("object-key"));
    }

    private static DecConfigObjectStorage config(String name, String value, DecBackend backend) {
        DecConfigObjectStorage config = new DecConfigObjectStorage();
        config.setNmConfigObjectStorage(name);
        config.setDsValoreConfigObjectStorage(value);
        config.setDecBackend(backend);
        return config;
    }

    private static DecBackend backend(String name, Long id, String uri) {
        DecBackend backend = new DecBackend();
        backend.setIdDecBackend(id);
        backend.setNmBackend(name);
        backend.setNmTipoBackend("OS");
        backend.setDlBackendUri(uri);
        return backend;
    }

    private static ObjectStorageBackend objectStorageBackend(String name, Long id, String uri,
            String bucket, String accessKey, String secretKey) {
        return new ObjectStorageBackend() {
            @Override
            public URI getAddress() {
                return URI.create(uri);
            }

            @Override
            public String getBucket() {
                return bucket;
            }

            @Override
            public String getAccessKeyId() {
                return accessKey;
            }

            @Override
            public String getSecretKey() {
                return secretKey;
            }

            @Override
            public String getBackendName() {
                return name;
            }

            @Override
            public Long getBackendId() {
                return id;
            }
        };
    }

    private static final class FakeEntityManagerHandler implements InvocationHandler {

        private FakeQueryHandler queryHandler = new FakeQueryHandler();
        private FakeQueryHandler typedQueryHandler = new FakeQueryHandler();
        private FakeQueryHandler storedProcedureHandler = new FakeQueryHandler();
        private Object findResult;
        private RuntimeException findException;
        private Class<?> lastFindEntityClass;
        private Object lastFindId;
        private LockModeType lastFindLockMode;
        private Map<String, Object> lastFindProperties;
        private boolean flushCalled;
        private Object refreshedEntity;
        private Object persistedEntity;
        private java.util.function.Consumer<Object> persistConsumer;

        private EntityManager proxy() {
            return newProxy(this, EntityManager.class);
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) {
            return switch (method.getName()) {
            case "find" -> handleFind(args);
            case "createQuery" -> handleCreateQuery(args);
            case "createNamedStoredProcedureQuery" -> {
                storedProcedureHandler.lastNamedStoredProcedure = (String) args[0];
                yield newProxy(storedProcedureHandler, Query.class, StoredProcedureQuery.class);
            }
            case "flush" -> {
                flushCalled = true;
                yield null;
            }
            case "refresh" -> {
                refreshedEntity = args[0];
                yield null;
            }
            case "persist" -> {
                persistedEntity = args[0];
                if (persistConsumer != null) {
                    persistConsumer.accept(args[0]);
                }
                yield null;
            }
            case "unwrap" -> proxy;
            case "isOpen" -> true;
            default -> defaultValue(method.getReturnType());
            };
        }

        private Object handleFind(Object[] args) {
            if (findException != null) {
                throw findException;
            }
            lastFindEntityClass = (Class<?>) args[0];
            lastFindId = args[1];
            lastFindLockMode = args.length >= 3 && args[2] instanceof LockModeType lockMode
                    ? lockMode
                    : null;
            lastFindProperties = args.length == 4 ? castMap(args[3]) : new HashMap<>();
            return findResult;
        }

        private Object handleCreateQuery(Object[] args) {
            if (args.length == 2) {
                typedQueryHandler.lastQueryString = (String) args[0];
                typedQueryHandler.lastResultType = (Class<?>) args[1];
                return newProxy(typedQueryHandler, Query.class, TypedQuery.class);
            }
            queryHandler.lastQueryString = (String) args[0];
            return newProxy(queryHandler, Query.class);
        }

        @SuppressWarnings("unchecked")
        private Map<String, Object> castMap(Object arg) {
            return arg == null ? new HashMap<>() : new LinkedHashMap<>((Map<String, Object>) arg);
        }
    }

    private static final class FakeQueryHandler implements InvocationHandler {
        private final Map<String, Object> parameters = new LinkedHashMap<>();
        private Object singleResult;
        private List<?> resultList = new ArrayList<>();
        private boolean executed;
        private String lastQueryString;
        private Class<?> lastResultType;
        private String lastNamedStoredProcedure;

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) {
            return switch (method.getName()) {
            case "setParameter" -> {
                parameters.put(String.valueOf(args[0]), args[1]);
                yield proxy;
            }
            case "getSingleResult" -> singleResult;
            case "getResultList" -> resultList;
            case "execute" -> {
                executed = true;
                yield true;
            }
            case "unwrap" -> proxy;
            default -> defaultValue(method.getReturnType());
            };
        }
    }

    private static final class FakeAwsClient {
        private final FakeS3Handler s3Handler = new FakeS3Handler();
        private URI lastAddress;
        private String lastAccessKey;
        private String lastSecretKey;
        private final AwsClient awsClient = new AwsClient() {
            @Override
            public S3Client getClient(URI storageAddress, String accessKeyId, String secretKey) {
                lastAddress = storageAddress;
                lastAccessKey = accessKeyId;
                lastSecretKey = secretKey;
                return newProxy(s3Handler, S3Client.class);
            }
        };
    }

    private static final class FakeS3Handler implements InvocationHandler {
        private DeleteObjectRequest lastDeleteRequest;
        private RuntimeException deleteException;

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) {
            return switch (method.getName()) {
            case "deleteObject" -> {
                lastDeleteRequest = (DeleteObjectRequest) args[0];
                if (deleteException != null) {
                    throw deleteException;
                }
                yield null;
            }
            case "serviceName" -> "s3";
            case "close" -> null;
            default -> defaultValue(method.getReturnType());
            };
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T newProxy(InvocationHandler handler, Class<?>... interfaces) {
        return (T) Proxy.newProxyInstance(SacerPingDaoUnitTest.class.getClassLoader(), interfaces,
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
}
