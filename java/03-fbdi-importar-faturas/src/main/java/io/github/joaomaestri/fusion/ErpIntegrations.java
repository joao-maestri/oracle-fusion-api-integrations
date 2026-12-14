package io.github.joaomaestri.fusion;

import com.fasterxml.jackson.databind.JsonNode;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Carga em massa (FBDI) e acompanhamento de jobs ESS pelo recurso REST erpintegrations.
 * Fluxo: ZIP com os CSVs do template FBDI, importBulkData, acompanhar o job. Sem OIC.
 */
public final class ErpIntegrations {

    public static final Set<String> STATUS_FINAIS =
            Set.of("SUCCEEDED", "WARNING", "ERROR", "CANCELED", "EXPIRED");

    private final FusionClient client;

    public ErpIntegrations(FusionClient client) {
        this.client = client;
    }

    /** Monta o ZIP do FBDI a partir de {nome do CSV: conteúdo}. */
    public static byte[] montarZip(Map<String, String> arquivos) {
        try (ByteArrayOutputStream buf = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(buf)) {
            for (var e : arquivos.entrySet()) {
                zip.putNextEntry(new ZipEntry(e.getKey()));
                zip.write(e.getValue().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
            zip.finish();
            return buf.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Chama importBulkData e devolve o RequestId do job ESS. */
    public String importarBulk(byte[] zip, String nomeArquivo, String documentAccount,
                               String jobName, String parameterList) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("OperationName", "importBulkData");
        corpo.put("DocumentContent", Base64.getEncoder().encodeToString(zip));
        corpo.put("ContentType", "zip");
        corpo.put("FileName", nomeArquivo);
        corpo.put("DocumentAccount", documentAccount);
        corpo.put("JobName", jobName);
        corpo.put("ParameterList", parameterList);
        corpo.put("NotificationCode", "10");
        return client.post("erpintegrations", corpo).path("ReqstId").asText();
    }

    /** Consulta o status do job ESS (finder ESSJobStatusRF). */
    public String statusJob(String requestId) {
        JsonNode r = client.get("erpintegrations",
                Map.of("finder", "ESSJobStatusRF;requestId=" + requestId, "onlyData", "true"));
        JsonNode itens = r.path("items");
        return itens.size() == 0 ? "UNKNOWN" : itens.get(0).path("RequestStatus").asText();
    }

    /** Espera o job terminar e devolve o status final. */
    public String aguardarJob(String requestId, long intervaloMs, long timeoutMs) throws InterruptedException {
        long limite = System.currentTimeMillis() + timeoutMs;
        while (true) {
            String st = statusJob(requestId);
            if (STATUS_FINAIS.contains(st)) {
                return st;
            }
            if (System.currentTimeMillis() > limite) {
                throw new IllegalStateException("Job " + requestId + " ainda em " + st);
            }
            Thread.sleep(intervaloMs);
        }
    }
}
