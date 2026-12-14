package io.github.joaomaestri.fusion.exemplos;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.joaomaestri.fusion.FusionClient;
import io.github.joaomaestri.fusion.FusionConfig;
import io.github.joaomaestri.fusion.FusionException;

import java.util.List;
import java.util.Map;

/** Cria uma fatura de Contas a Pagar pela API REST /invoices. Dados fictícios. */
public class CriarFaturaAp {
    public static void main(String[] args) {
        FusionClient client = new FusionClient(FusionConfig.fromEnv());

        Map<String, Object> fatura = Map.of(
                "InvoiceNumber", "NF-000123",
                "InvoiceCurrency", "BRL",
                "InvoiceAmount", 1500.00,
                "InvoiceDate", "2026-12-01",
                "BusinessUnit", "BU Exemplo",
                "Supplier", "Fornecedor Exemplo Ltda",
                "SupplierSite", "MATRIZ",
                "InvoiceType", "Standard",
                "invoiceLines", List.of(Map.of(
                        "LineNumber", 1,
                        "LineType", "Item",
                        "LineAmount", 1500.00,
                        "Description", "Consultoria dezembro",
                        "DistributionCombination", "01-000-4100-0000-000")));
        try {
            JsonNode criada = client.post("invoices", fatura);
            System.out.println("Fatura criada: " + criada.path("InvoiceId").asText());
        } catch (FusionException e) {
            System.err.println("Falhou com " + e.status() + ":\n" + e.body());
            System.exit(1);
        }
    }
}
