package io.github.joaomaestri.fusion;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Servidor falso local que imita as respostas do Oracle Fusion, só para testes. */
public final class FusionFalso {

    public final HttpServer srv;
    public final String base;
    public final List<String> offsets = new ArrayList<>();
    public final AtomicInteger falhas = new AtomicInteger();
    public volatile String ultimoCorpo;
    public volatile String ultimoAuth;

    public FusionFalso() throws IOException {
        srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        String rest = "/fscmRestApi/resources/11.13.18.05/";
        srv.createContext(rest + "suppliers", ex -> {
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
        srv.createContext(rest + "invoices", ex -> {
            ultimoCorpo = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            if (ultimoCorpo.contains("INVALIDO")) {
                responder(ex, 400, "{\"detail\":\"Supplier invalido\"}");
            } else {
                responder(ex, 201, "{\"InvoiceId\":300000123,\"InvoiceNumber\":\"NF-1\"}");
            }
        });
        srv.createContext(rest + "erpintegrations", ex -> {
            if ("POST".equals(ex.getRequestMethod())) {
                ultimoCorpo = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                responder(ex, 201, "{\"ReqstId\":\"987654\"}");
            } else {
                responder(ex, 200, "{\"items\":[{\"RequestStatus\":\"SUCCEEDED\"}]}");
            }
        });
        srv.createContext("/xmlpserver/services/ExternalReportWSSService", ex -> {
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

    public FusionClient client() {
        return new FusionClient(FusionConfig.basic(base, "usuario", "senha"),
                HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build());
    }

    public void parar() {
        srv.stop(0);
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
