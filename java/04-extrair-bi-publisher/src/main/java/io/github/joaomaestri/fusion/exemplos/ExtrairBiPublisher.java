package io.github.joaomaestri.fusion.exemplos;

import io.github.joaomaestri.fusion.BiPublisher;
import io.github.joaomaestri.fusion.FusionClient;
import io.github.joaomaestri.fusion.FusionConfig;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** Executa um relatório BI Publisher e salva o CSV. */
public class ExtrairBiPublisher {
    public static void main(String[] args) throws Exception {
        FusionClient client = new FusionClient(FusionConfig.fromEnv());
        byte[] csv = new BiPublisher(client).executar(
                "/Custom/Integracoes/FaturasAbertas.xdo",
                Map.of("P_DATA_DE", "2026-12-01", "P_DATA_ATE", "2026-12-31"),
                "csv");
        Files.write(Path.of("faturas_abertas.csv"), csv);
        System.out.println(csv.length + " bytes salvos em faturas_abertas.csv");
    }
}
