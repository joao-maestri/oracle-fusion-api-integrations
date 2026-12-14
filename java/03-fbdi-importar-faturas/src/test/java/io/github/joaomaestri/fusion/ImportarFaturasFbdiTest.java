package io.github.joaomaestri.fusion;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;

class ImportarFaturasFbdiTest {
    FusionFalso fusion;

    @BeforeEach void subir() throws Exception { fusion = new FusionFalso(); }
    @AfterEach void parar() { fusion.parar(); }

    @Test
    void montaPayloadELeStatus() throws Exception {
        ErpIntegrations erp = new ErpIntegrations(fusion.client());
        byte[] zip = ErpIntegrations.montarZip(Map.of("ApInvoicesInterface.csv", "1,BU Exemplo\n"));
        String id = erp.importarBulk(zip, "carga.zip", "fin$/payables$/import$", "/job,APXIIMPT", "#NULL");
        assertEquals("987654", id);
        JsonNode payload = new ObjectMapper().readTree(fusion.ultimoCorpo);
        assertEquals("importBulkData", payload.path("OperationName").asText());
        try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(
                Base64.getDecoder().decode(payload.path("DocumentContent").asText())))) {
            assertEquals("ApInvoicesInterface.csv", z.getNextEntry().getName());
            assertEquals("1,BU Exemplo\n", new String(z.readAllBytes(), StandardCharsets.UTF_8));
        }
        assertEquals("SUCCEEDED", erp.aguardarJob(id, 0, 1000));
    }
}
