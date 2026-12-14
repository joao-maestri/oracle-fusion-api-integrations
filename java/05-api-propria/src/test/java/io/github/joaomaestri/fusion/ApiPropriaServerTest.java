package io.github.joaomaestri.fusion;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import io.github.joaomaestri.fusion.exemplos.ApiPropriaServer;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.*;

class ApiPropriaServerTest {
    FusionFalso fusion;
    HttpServer api;
    String url;
    final HttpClient http = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build();
    final ObjectMapper json = new ObjectMapper();

    @BeforeEach
    void subir() throws Exception {
        fusion = new FusionFalso();
        api = ApiPropriaServer.criar(fusion.client(), 0);
        api.start();
        url = "http://127.0.0.1:" + api.getAddress().getPort();
    }

    @AfterEach
    void parar() {
        api.stop(0);
        fusion.parar();
    }

    @Test
    void criaFaturaTraduzindoParaOFusion() throws Exception {
        String corpo = "{\"numero\":\"NF-1\",\"fornecedor\":\"Fornecedor Exemplo\",\"site\":\"MATRIZ\","
                + "\"unidadeNegocio\":\"BU Exemplo\",\"data\":\"2026-12-01\","
                + "\"linhas\":[{\"valor\":10,\"descricao\":\"a\",\"conta\":\"1\"},{\"valor\":5.5,\"descricao\":\"b\",\"conta\":\"1\"}]}";
        HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create(url + "/faturas"))
                .POST(HttpRequest.BodyPublishers.ofString(corpo)).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(201, r.statusCode());
        JsonNode enviado = json.readTree(fusion.ultimoCorpo);
        assertEquals(15.5, enviado.path("InvoiceAmount").asDouble());
        assertEquals(2, enviado.path("invoiceLines").size());
    }

    @Test
    void validaEntrada() throws Exception {
        HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create(url + "/faturas"))
                .POST(HttpRequest.BodyPublishers.ofString("{\"numero\":\"x\"}")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(422, r.statusCode());
    }

    @Test
    void listaFornecedores() throws Exception {
        HttpResponse<String> f = http.send(HttpRequest.newBuilder(URI.create(url + "/fornecedores")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(7, json.readTree(f.body()).size());
    }
}
