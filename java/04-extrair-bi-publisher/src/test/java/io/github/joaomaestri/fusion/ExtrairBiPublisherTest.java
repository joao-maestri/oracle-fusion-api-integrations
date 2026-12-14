package io.github.joaomaestri.fusion;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ExtrairBiPublisherTest {
    FusionFalso fusion;

    @BeforeEach void subir() throws Exception { fusion = new FusionFalso(); }
    @AfterEach void parar() { fusion.parar(); }

    @Test
    void devolveCsv() {
        byte[] csv = new BiPublisher(fusion.client()).executar("/Custom/Teste.xdo", Map.of("P_DATA", "2026-12-01"), "csv");
        assertEquals("ID,VALOR\n1,10.5\n", new String(csv, StandardCharsets.UTF_8));
        assertTrue(fusion.ultimoCorpo.contains("<pub:reportAbsolutePath>/Custom/Teste.xdo</pub:reportAbsolutePath>"));
        assertTrue(fusion.ultimoCorpo.contains("<pub:name>P_DATA</pub:name>"));
    }
}
