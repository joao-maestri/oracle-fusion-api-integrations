package io.github.joaomaestri.fusion.exemplos;

import io.github.joaomaestri.fusion.ErpIntegrations;
import io.github.joaomaestri.fusion.FusionClient;
import io.github.joaomaestri.fusion.FusionConfig;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Carga em massa de faturas AP por FBDI. Confira o ParameterList do job
 * "Import Payables Invoices" na sua versão do Fusion e ajuste.
 */
public class ImportarFaturasFbdi {
    public static void main(String[] args) throws Exception {
        FusionClient client = new FusionClient(FusionConfig.fromEnv());
        ErpIntegrations erp = new ErpIntegrations(client);

        Map<String, String> csvs = new LinkedHashMap<>();
        csvs.put("ApInvoicesInterface.csv",
                "1001,BU Exemplo,EXTERNAL,NF-000123,1500.00,2026/12/01,Fornecedor Exemplo Ltda,,MATRIZ,BRL,Consultoria,,STANDARD\n");
        csvs.put("ApInvoiceLinesInterface.csv",
                "1001,1,ITEM,1500.00,Consultoria dezembro,01-000-4100-0000-000\n");

        String requestId = erp.importarBulk(
                ErpIntegrations.montarZip(csvs),
                "apinvoiceimport.zip",
                "fin$/payables$/import$",
                "/oracle/apps/ess/financials/payables/invoices/transactions,APXIIMPT",
                "#NULL,BU Exemplo,N,#NULL,#NULL,#NULL,1000,EXTERNAL,#NULL,N,N,#NULL,#NULL,1");
        System.out.println("Job enviado, RequestId = " + requestId);
        System.out.println("Status final: " + erp.aguardarJob(requestId, 20_000, 3_600_000));
    }
}
