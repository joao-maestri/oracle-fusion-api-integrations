"""Carga em massa de faturas AP por FBDI, sem OIC.

1. Gere os CSVs no layout do template FBDI de Payables
   (AP_INVOICES_INTERFACE.csv e AP_INVOICE_LINES_INTERFACE.csv).
2. Este script monta o ZIP, envia pelo importBulkData e acompanha o job.

O ParameterList segue a ordem de parâmetros do job "Import Payables Invoices".
Confira na sua versão do Fusion (Scheduled Processes) e ajuste.
"""

from pathlib import Path

from fusion_client import FusionClient, FusionConfig, erp

client = FusionClient(FusionConfig.from_env())

pasta = Path(__file__).parent / "dados_exemplo"
zip_bytes = erp.montar_zip(
    {
        "ApInvoicesInterface.csv": (pasta / "ApInvoicesInterface.csv").read_text(encoding="utf-8"),
        "ApInvoiceLinesInterface.csv": (pasta / "ApInvoiceLinesInterface.csv").read_text(encoding="utf-8"),
    }
)

request_id = erp.importar_bulk(
    client,
    zip_bytes,
    nome_arquivo="apinvoiceimport.zip",
    document_account="fin$/payables$/import$",
    job_name="/oracle/apps/ess/financials/payables/invoices/transactions,APXIIMPT",
    # BU, ledger, origem, grupo... (exemplo; ajuste para a sua instância)
    parameter_list="#NULL,BU Exemplo,N,#NULL,#NULL,#NULL,1000,EXTERNAL,#NULL,N,N,#NULL,#NULL,1",
)
print("Job enviado, RequestId =", request_id)

status = erp.aguardar_job(client, request_id, intervalo=20)
print("Status final:", status)

if status != "SUCCEEDED":
    log = erp.baixar_saida_job(client, request_id, file_type="log")
    Path(f"job_{request_id}_log.zip").write_bytes(log)
    print("Log salvo para análise.")
