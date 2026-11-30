package it.eng.parer.versamentofascicoli.exceptions;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class ExceptionBuildersUnitTest {

    @Test
    void shouldBuildAppGenericRuntimeExceptionFromBuilder() {
        RuntimeException cause = new RuntimeException("boom");

        AppGenericRuntimeException ex = AppGenericRuntimeException.builder()
                .category(ErrorCategory.HIBERNATE)
                .message("Error {0}", 10)
                .cause(cause)
                .build();

        assertEquals("Error 10", ex.getMessage());
        assertEquals(ErrorCategory.HIBERNATE, ex.getCategory());
        assertSame(cause, ex.getCause());
    }

    @Test
    void shouldSupportAppGenericRuntimeExceptionConstructors() {
        RuntimeException cause = new RuntimeException("boom");

        AppGenericRuntimeException withMessageAndCause = new AppGenericRuntimeException("msg",
                cause,
                ErrorCategory.INTERNAL_ERROR);
        AppGenericRuntimeException withCause = new AppGenericRuntimeException(cause,
                ErrorCategory.HIBERNATE);
        AppGenericRuntimeException withMessage = new AppGenericRuntimeException("msg2",
                ErrorCategory.HIBERNATE);

        assertEquals("msg", withMessageAndCause.getMessage());
        assertSame(cause, withMessageAndCause.getCause());
        assertEquals(ErrorCategory.INTERNAL_ERROR, withMessageAndCause.getCategory());
        assertSame(cause, withCause.getCause());
        assertEquals(ErrorCategory.HIBERNATE, withCause.getCategory());
        assertEquals("msg2", withMessage.getMessage());
    }

    @Test
    void shouldBuildObjectStorageExceptionWithAllFields() {
        RuntimeException cause = new RuntimeException("os-boom");

        ObjectStorageException ex = ObjectStorageException.builder()
                .bucket("bucket-a")
                .key("key-a")
                .eTag("etag-a")
                .message("Delete failed {0}", "x")
                .cause(cause)
                .build();

        assertEquals("bucket-a", ex.bucket());
        assertEquals("key-a", ex.key());
        assertEquals("etag-a", ex.eTag());
        assertEquals("Delete failed x", ex.message());
        assertSame(cause, ex.cause());
    }

    @Test
    void shouldBuildObjectStorageExceptionWithSimpleMessage() {
        ObjectStorageException ex = ObjectStorageException.builder().message("plain").build();

        assertEquals("plain", ex.message());
        assertNull(ex.bucket());
        assertNull(ex.key());
        assertNull(ex.eTag());
    }
}
