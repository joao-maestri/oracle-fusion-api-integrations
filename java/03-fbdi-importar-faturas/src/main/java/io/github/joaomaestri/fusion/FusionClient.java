package io.github.joaomaestri.fusion;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Cliente para as APIs REST do Oracle Fusion Cloud ERP (fscmRestApi) e serviços SOAP.
 *
 * <p>Faz o que o OIC faria, mas no seu código: autenticação, paginação, retry com backoff
 * e erro com a resposta completa do Fusion. Só depende do JDK 17 e do Jackson.
 */
public class FusionClient {

    public static final String REST_VERSION = "11.13.18.05";
    public static final String ADF_JSON = "application/vnd.oracle.adf.resourceitem+json";
    private static final Set<Integer> RETRY_STATUS = Set.of(429, 500, 502, 503, 504);

    private final FusionConfig cfg;
    private final HttpClient http;
    private final ObjectMapper json = new ObjectMapper();

    private String token;
    private Instant tokenExpiraEm = Instant.EPOCH;

    public FusionClient(FusionConfig cfg) {
        this(cfg, HttpClient.newBuilder().connectTimeout(cfg.timeout()).build());
    }

    public FusionClient(FusionConfig cfg, HttpClient http) {
        if (!cfg.usaOAuth() && (cfg.username() == null || cfg.password() == null)) {
            throw new IllegalArgumentException(
                    "Informe usuário/senha (Basic) ou tokenUrl/clientId/clientSecret (OAuth).");
        }
        this.cfg = cfg;
        this.http = http;
    }

    public FusionConfig config() { return cfg; }
    public ObjectMapper mapper() { return json; }

    // ---------------- URLs ----------------

    public String restUrl(String recurso) {
        String r = recurso.startsWith("/") ? recurso.substring(1) : recurso;
        return cfg.baseUrl() + "/fscmRestApi/resources/" + REST_VERSION + "/" + r;
    }

    // ---------------- autenticação ----------------

    public synchronized String authorizationHeader() {
        if (!cfg.usaOAuth()) {
            String par = cfg.username() + ":" + cfg.password();
            return "Basic " + Base64.getEncoder().encodeToString(par.getBytes(StandardCharsets.UTF_8));
        }
        if (token == null || Instant.now().isAfter(tokenExpiraEm.minusSeconds(60))) {
            buscarToken();
        }
        return "Bearer " + token;
    }

    private void buscarToken() {
        String form = "grant_type=client_credentials&scope=" + enc(cfg.scope() == null ? "" : cfg.scope());
        String basic = Base64.getEncoder().encodeToString(
                (cfg.clientId() + ":" + cfg.clientSecret()).getBytes(StandardCharsets.UTF_8));
        HttpRequest req = HttpRequest.newBuilder(URI.create(cfg.tokenUrl()))
                .timeout(cfg.timeout())
                .header("Authorization", "Basic " + basic)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        HttpResponse<String> resp = enviar(req);
        if (resp.statusCode() != 200) {
            throw new FusionException(resp.statusCode(), resp.body(), cfg.tokenUrl());
        }
        try {
            JsonNode n = json.readTree(resp.body());
            token = n.get("access_token").asText();
            tokenExpiraEm = Instant.now().plusSeconds(n.path("expires_in").asLong(3600));
        } catch (IOException e) {
            throw new IllegalStateException("Resposta de token inválida", e);
        }
    }

    // ---------------- requisição com retry ----------------

    public HttpResponse<byte[]> request(String metodo, String url, byte[] corpo, String contentType) {
        int tentativa = 0;
        while (true) {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                    .timeout(cfg.timeout())
                    .header("Authorization", authorizationHeader())
                    .header("Accept", "application/json");
            if (contentType != null) {
                b.header("Content-Type", contentType);
            }
            b.method(metodo, corpo == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofByteArray(corpo));
            HttpResponse<byte[]> resp = enviarBytes(b.build());
            int st = resp.statusCode();
            if (st < 400) {
                return resp;
            }
            if (RETRY_STATUS.contains(st) && tentativa < cfg.maxRetries()) {
                long espera = resp.headers().firstValue("Retry-After")
                        .map(Long::parseLong).orElse((long) Math.pow(2, tentativa));
                dormir(espera * 1000);
                tentativa++;
                continue;
            }
            throw new FusionException(st, new String(resp.body(), StandardCharsets.UTF_8), url);
        }
    }

    // ---------------- atalhos REST ----------------

    public JsonNode get(String recurso, Map<String, String> params) {
        String url = restUrl(recurso) + query(params);
        return ler(request("GET", url, null, null).body());
    }

    public JsonNode post(String recurso, Object corpo) {
        return ler(request("POST", restUrl(recurso), escrever(corpo), ADF_JSON).body());
    }

    public JsonNode patch(String recurso, Object corpo) {
        return ler(request("PATCH", restUrl(recurso), escrever(corpo), ADF_JSON).body());
    }

    /** Percorre todas as páginas de um recurso REST (limit/offset/hasMore). */
    public void paginate(String recurso, String q, String fields, int limit, Consumer<JsonNode> porItem) {
        int offset = 0;
        while (true) {
            Map<String, String> p = new LinkedHashMap<>();
            p.put("limit", String.valueOf(limit));
            p.put("offset", String.valueOf(offset));
            p.put("onlyData", "true");
            if (q != null) p.put("q", q);
            if (fields != null) p.put("fields", fields);
            JsonNode pagina = get(recurso, p);
            JsonNode itens = pagina.path("items");
            itens.forEach(porItem);
            if (!pagina.path("hasMore").asBoolean(false) || itens.size() == 0) {
                return;
            }
            offset += itens.size();
        }
    }

    public List<JsonNode> listAll(String recurso, String q, String fields, int limit) {
        List<JsonNode> todos = new ArrayList<>();
        paginate(recurso, q, fields, limit, todos::add);
        return todos;
    }

    // ---------------- utilitários ----------------

    static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }

    static String query(Map<String, String> params) {
        if (params == null || params.isEmpty()) return "";
        return "?" + params.entrySet().stream()
                .map(e -> enc(e.getKey()) + "=" + enc(e.getValue()))
                .collect(Collectors.joining("&"));
    }

    JsonNode ler(byte[] corpo) {
        try {
            return corpo.length == 0 ? json.createObjectNode() : json.readTree(corpo);
        } catch (IOException e) {
            throw new IllegalStateException("JSON inválido do Fusion", e);
        }
    }

    byte[] escrever(Object corpo) {
        try {
            return json.writeValueAsBytes(corpo);
        } catch (IOException e) {
            throw new IllegalArgumentException(e);
        }
    }

    private HttpResponse<String> enviar(HttpRequest req) {
        try {
            return http.send(req, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new IllegalStateException("Falha de rede: " + req.uri(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private HttpResponse<byte[]> enviarBytes(HttpRequest req) {
        try {
            return http.send(req, HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException e) {
            throw new IllegalStateException("Falha de rede: " + req.uri(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static void dormir(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
