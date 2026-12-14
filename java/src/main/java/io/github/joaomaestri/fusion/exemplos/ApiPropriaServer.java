package io.github.joaomaestri.fusion.exemplos;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.joaomaestri.fusion.FusionClient;
import io.github.joaomaestri.fusion.FusionConfig;
import io.github.joaomaestri.fusion.FusionException;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;

/**
 * A sua própria API na frente do Fusion: o papel que o OIC faria, sem o OIC
 * e sem framework (só o HttpServer do JDK).
 *
 * <pre>
 * GET  /fornecedores        lista fornecedores ativos
 * POST /faturas             {"numero","fornecedor","site","unidadeNegocio","data","linhas":[{"valor","descricao","conta"}]}
 * </pre>
 */
public class ApiPropriaServer {

    private static final ObjectMapper JSON = new ObjectMapper();

    public static void main(String[] args) throws IOException {
        FusionClient fusion = new FusionClient(FusionConfig.fromEnv());
        int porta = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        HttpServer server = criar(fusion, porta);
        server.start();
        System.out.println("API própria no ar em http://localhost:" + porta);
    }

    public static HttpServer criar(FusionClient fusion, int porta) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(porta), 0);

        server.createContext("/fornecedores", ex -> {
            if (!"GET".equals(ex.getRequestMethod())) { responder(ex, 405, erro("use GET")); return; }
            try {
                ArrayNode saida = JSON.createArrayNode();
                fusion.paginate("suppliers", "Status='ACTIVE'", "SupplierId,Supplier", 500, f -> saida.addObject()
                        .put("id", f.path("SupplierId").asLong())
                        .put("nome", f.path("Supplier").asText()));
                responder(ex, 200, saida);
            } catch (FusionException e) {
                responder(ex, 502, erro("Fusion " + e.status()));
            }
        });

        server.createContext("/faturas", ex -> {
            if (!"POST".equals(ex.getRequestMethod())) { responder(ex, 405, erro("use POST")); return; }
            JsonNode in;
            try {
                in = JSON.readTree(ex.getRequestBody());
            } catch (IOException e) {
                responder(ex, 400, erro("JSON inválido"));
                return;
            }
            List<String> faltando = new ArrayList<>();
            for (String campo : List.of("numero", "fornecedor", "site", "unidadeNegocio", "data", "linhas")) {
                if (!in.hasNonNull(campo)) faltando.add(campo);
            }
            if (!faltando.isEmpty()) { responder(ex, 422, erro("faltando: " + faltando)); return; }
            try {
                JsonNode criada = fusion.post("invoices", paraFusion(in));
                ObjectNode out = JSON.createObjectNode()
                        .put("invoiceId", criada.path("InvoiceId").asText())
                        .put("numero", criada.path("InvoiceNumber").asText());
                responder(ex, 201, out);
            } catch (FusionException e) {
                responder(ex, 502, erro("Fusion " + e.status() + ": " + e.body()));
            }
        });
        return server;
    }

    /** Traduz o contrato da SUA API para o payload do Fusion. */
    public static ObjectNode paraFusion(JsonNode in) {
        ObjectNode f = JSON.createObjectNode();
        ArrayNode linhas = f.putArray("invoiceLines");
        double total = 0;
        int n = 1;
        for (JsonNode l : in.path("linhas")) {
            double valor = l.path("valor").asDouble();
            total += valor;
            linhas.addObject()
                    .put("LineNumber", n++)
                    .put("LineType", "Item")
                    .put("LineAmount", valor)
                    .put("Description", l.path("descricao").asText())
                    .put("DistributionCombination", l.path("conta").asText());
        }
        f.put("InvoiceNumber", in.path("numero").asText())
                .put("InvoiceCurrency", in.path("moeda").asText("BRL"))
                .put("InvoiceAmount", Math.round(total * 100) / 100.0)
                .put("InvoiceDate", in.path("data").asText())
                .put("BusinessUnit", in.path("unidadeNegocio").asText())
                .put("Supplier", in.path("fornecedor").asText())
                .put("SupplierSite", in.path("site").asText());
        return f;
    }

    private static ObjectNode erro(String msg) {
        return JSON.createObjectNode().put("erro", msg);
    }

    private static void responder(HttpExchange ex, int status, JsonNode corpo) throws IOException {
        byte[] dados = JSON.writeValueAsBytes(corpo);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.sendResponseHeaders(status, dados.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(dados);
        }
    }
}
