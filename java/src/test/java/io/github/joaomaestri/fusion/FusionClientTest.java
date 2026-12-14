package io.github.joaomaestri.fusion;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.joaomaestri.fusion.exemplos.ApiPropriaServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;

/** Testes contra um servidor falso local que imita as respostas do Fusion. */
class FusionClientTest {

    static HttpServer srv;
    static String base;
    static final ObjectMapper JSON = new ObjectMapper();
    static final List<String> offsets = new ArrayList<>();
    static final AtomicInteger falhas = new AtomicInteger();
    static volatile String ultimoCorpo;
    static volatile String ultimoAuth;

    FusionClient client;

    @BeforeAll
    static void subir() throws IOException {
        srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        srv.createContext("/fscmRestApi/resources/11.13.18.05/suppliers", ex -> {
            ultimoAuth = ex.getRequestHeaders().getFirst("Authorization");
            if (falhas.getAndUpdate(n -> n > 0 ? n - 1 : 0) > 0) {
                ex.getResponseHeaders().set("Retry-After", "0");
                responder(ex, 503, "{}");
                return;
            }
            String q = ex.getRequestURI().getQuery();
            int limit = Integer.parseInt(param(q, "limit"));
            int offset = Integer.parseInt(param(q, "offset"));
            offsets.add(String.valueOf(offset));
            StringBuilder itens = new StringBuilder();
            for (int i = offset + 1; i <= Math.min(offset + limit, 7); i++) {
                if (itens.length() > 0) itens.append(',');
                itens.append("{\"SupplierId\":").append(i).append(",\"Supplier\":\"Fornecedor ").append(i).append("\"}");
            }
            responder(ex, 200, "{\"items\":[" + itens + "],\"hasMore\":" + (offset + limit < 7) + "}");
        });
        srv.createContext("/fscmRestApi/resources/11.13.18.05/invoices", ex -> {
            ultimoCorpo = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            if (ultimoCorpo.contains("INVALIDO")) {
                responder(ex, 400, "{\"detail\":\"Supplier invalido\"}");
            } else {
                responder(ex, 201, "{\"InvoiceId\":300000123,\"InvoiceNumber\":\"NF-1\"}");
            }
        });
        srv.createContext("/fscmRestApi/resources/11.13.18.05/erpintegrations", ex -> {
            if ("POST".equals(ex.getRequestMethod())) {
                ultimoCorpo = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                responder(ex, 201, "{\"ReqstId\":\"987654\"}");
            } else {
                responder(ex, 200, "{\"items\":[{\"RequestStatus\":\"SUCCEEDED\"}]}");
            }
        });
        srv.createContext(BiPublisher.SERVICO, ex -> {
            ultimoCorpo = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String b64 = Base64.getEncoder().encodeToString("ID,VALOR\n1,10.5\n".getBytes(StandardCharsets.UTF_8));
            responder(ex, 200, "<env:Envelope xmlns:env=\"http://www.w3.org/2003/05/soap-envelope\"><env:Body>"
                    + "<ns2:runReportResponse xmlns:ns2=\"http://xmlns.oracle.com/oxp/service/PublicReportService\">"
                    + "<ns2:runReportReturn><ns2:reportBytes>" + b64 + "</ns2:reportBytes></ns2:runReportReturn>"
                    + "</ns2:runReportResponse></env:Body></env:Envelope>");
        });
        srv.start();
        base = "http://127.0.0.1:" + srv.getAddress().getPort();
    }

    @AfterAll
    static void derrubar() {
        srv.stop(0);
    }

    @BeforeEach
    void novo() {
        offsets.clear();
        falhas.set(0);
        client = new FusionClient(FusionConfig.basic(base, "usuario", "senha"),
                HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build());
    }

    @Test
    void paginacaoPercorreTodasAsPaginas() {
        List<JsonNode> todos = client.listAll("suppliers", null, null, 3);
        assertEquals(7, todos.size());
        assertEquals(List.of("0", "3", "6"), offsets);
        assertTrue(ultimoAuth.startsWith("Basic "));
    }

    @Test
    void retryEm503() {
        falhas.set(2);
        assertEquals(7, client.listAll("suppliers", null, null, 100).size());
    }

    @Test
    void erroTrazCorpoDoFusion() {
        FusionException e = assertThrows(FusionException.class,
                () -> client.post("invoices", Map.of("InvoiceNumber", "INVALIDO")));
        assertEquals(400, e.status());
        assertTrue(e.body().contains("Supplier invalido"));
    }

    @Test
    void fbdiMontaPayloadELeStatus() throws Exception {
        ErpIntegrations erp = new ErpIntegrations(client);
        byte[] zip = ErpIntegrations.montarZip(Map.of("ApInvoicesInterface.csv", "1,BU Exemplo\n"));
        String id = erp.importarBulk(zip, "carga.zip", "fin$/payables$/import$", "/job,APXIIMPT", "#NULL");
        assertEquals("987654", id);
        JsonNode payload = JSON.readTree(ultimoCorpo);
        assertEquals("importBulkData", payload.path("OperationName").asText());
        try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(
                Base64.getDecoder().decode(payload.path("DocumentContent").asText())))) {
            assertEquals("ApInvoicesInterface.csv", z.getNextEntry().getName());
            assertEquals("1,BU Exemplo\n", new String(z.readAllBytes(), StandardCharsets.UTF_8));
        }
        assertEquals("SUCCEEDED", erp.aguardarJob(id, 0, 1000));
    }

    @Test
    void biPublisherDevolveCsv() {
        byte[] csv = new BiPublisher(client).executar("/Custom/Teste.xdo", Map.of("P_DATA", "2026-12-01"), "csv");
        assertEquals("ID,VALOR\n1,10.5\n", new String(csv, StandardCharsets.UTF_8));
        assertTrue(ultimoCorpo.contains("<pub:reportAbsolutePath>/Custom/Teste.xdo</pub:reportAbsolutePath>"));
        assertTrue(ultimoCorpo.contains("<pub:name>P_DATA</pub:name>"));
    }

    @Test
    void apiPropriaTraduzEChamaOFusion() throws Exception {
        HttpServer api = ApiPropriaServer.criar(client, 0);
        api.start();
        try {
            HttpClient http = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build();
            String url = "http://127.0.0.1:" + api.getAddress().getPort();
            String corpo = "{\"numero\":\"NF-1\",\"fornecedor\":\"Fornecedor Exemplo\",\"site\":\"MATRIZ\","
                    + "\"unidadeNegocio\":\"BU Exemplo\",\"data\":\"2026-12-01\","
                    + "\"linhas\":[{\"valor\":10,\"descricao\":\"a\",\"conta\":\"1\"},{\"valor\":5.5,\"descricao\":\"b\",\"conta\":\"1\"}]}";
            HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create(url + "/faturas"))
                    .POST(HttpRequest.BodyPublishers.ofString(corpo)).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(201, r.statusCode());
            JsonNode enviado = JSON.readTree(ultimoCorpo);
            assertEquals(15.5, enviado.path("InvoiceAmount").asDouble());
            assertEquals(2, enviado.path("invoiceLines").size());

            HttpResponse<String> f = http.send(HttpRequest.newBuilder(URI.create(url + "/fornecedores")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(7, JSON.readTree(f.body()).size());
        } finally {
            api.stop(0);
        }
    }

    @Test
    void exigeCredenciais() {
        assertThrows(IllegalArgumentException.class,
                () -> new FusionClient(FusionConfig.basic(base, null, null)));
    }

    static String param(String q, String nome) {
        for (String p : q.split("&")) {
            String[] kv = p.split("=", 2);
            if (kv[0].equals(nome)) return kv[1];
        }
        return null;
    }

    static void responder(HttpExchange ex, int status, String corpo) throws IOException {
        byte[] b = corpo.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(status, b.length);
        ex.getResponseBody().write(b);
        ex.close();
    }
}
