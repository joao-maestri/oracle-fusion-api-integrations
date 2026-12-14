package io.github.joaomaestri.fusion;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CriarFaturaApTest {
    FusionFalso fusion;

    @BeforeEach void subir() throws Exception { fusion = new FusionFalso(); }
    @AfterEach void parar() { fusion.parar(); }

    @Test
    void criaFatura() {
        assertEquals(300000123L, fusion.client().post("invoices", Map.of("InvoiceNumber", "NF-1"))
                .path("InvoiceId").asLong());
    }

    @Test
    void erroTrazCorpoDoFusion() {
        FusionException e = assertThrows(FusionException.class,
                () -> fusion.client().post("invoices", Map.of("InvoiceNumber", "INVALIDO")));
        assertEquals(400, e.status());
        assertTrue(e.body().contains("Supplier invalido"));
    }
}
