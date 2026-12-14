package io.github.joaomaestri.fusion;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extração em volume por relatório BI Publisher (ExternalReportWSSService.runReport).
 * Você escreve o SQL no Data Model do BIP e chama o relatório por código.
 */
public final class BiPublisher {

    public static final String SERVICO = "/xmlpserver/services/ExternalReportWSSService";
    private static final Pattern REPORT_BYTES =
            Pattern.compile("<(?:\\w+:)?reportBytes>([^<]+)</(?:\\w+:)?reportBytes>");

    private final FusionClient client;

    public BiPublisher(FusionClient client) {
        this.client = client;
    }

    public static String montarEnvelope(String caminhoRelatorio, Map<String, String> parametros, String formato) {
        StringBuilder itens = new StringBuilder();
        if (parametros != null) {
            parametros.forEach((nome, valor) -> itens
                    .append("<pub:item><pub:name>").append(xml(nome)).append("</pub:name>")
                    .append("<pub:values><pub:item>").append(xml(valor)).append("</pub:item></pub:values>")
                    .append("</pub:item>"));
        }
        return "<soap:Envelope xmlns:soap=\"http://www.w3.org/2003/05/soap-envelope\" "
                + "xmlns:pub=\"http://xmlns.oracle.com/oxp/service/PublicReportService\">"
                + "<soap:Header/><soap:Body><pub:runReport><pub:reportRequest>"
                + "<pub:attributeFormat>" + xml(formato) + "</pub:attributeFormat>"
                + "<pub:flattenXML>false</pub:flattenXML>"
                + "<pub:parameterNameValues>" + itens + "</pub:parameterNameValues>"
                + "<pub:reportAbsolutePath>" + xml(caminhoRelatorio) + "</pub:reportAbsolutePath>"
                + "<pub:sizeOfDataChunkDownload>-1</pub:sizeOfDataChunkDownload>"
                + "</pub:reportRequest><pub:appParams></pub:appParams></pub:runReport></soap:Body></soap:Envelope>";
    }

    /** Executa o relatório e devolve o arquivo gerado (CSV, XML, XLSX...). */
    public byte[] executar(String caminhoRelatorio, Map<String, String> parametros, String formato) {
        byte[] envelope = montarEnvelope(caminhoRelatorio, parametros, formato).getBytes(StandardCharsets.UTF_8);
        byte[] resp = client.request("POST", client.config().baseUrl() + SERVICO, envelope,
                "application/soap+xml; charset=UTF-8").body();
        Matcher m = REPORT_BYTES.matcher(new String(resp, StandardCharsets.UTF_8));
        if (!m.find()) {
            throw new IllegalStateException("Resposta do BIP sem reportBytes");
        }
        return Base64.getMimeDecoder().decode(m.group(1).trim());
    }

    private static String xml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
