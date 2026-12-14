"""Cria uma fatura de Contas a Pagar (AP) pela API REST /invoices.

Os dados abaixo são fictícios. Ajuste Business Unit, fornecedor e site
para os cadastrados na sua instância.
"""

import json

from fusion_client import FusionClient, FusionConfig, FusionError

client = FusionClient(FusionConfig.from_env())

fatura = {
    "InvoiceNumber": "NF-000123",
    "InvoiceCurrency": "BRL",
    "InvoiceAmount": 1500.00,
    "InvoiceDate": "2026-12-01",
    "BusinessUnit": "BU Exemplo",
    "Supplier": "Fornecedor Exemplo Ltda",
    "SupplierSite": "MATRIZ",
    "InvoiceType": "Standard",
    "Description": "Serviço de consultoria - exemplo",
    "invoiceLines": [
        {
            "LineNumber": 1,
            "LineType": "Item",
            "LineAmount": 1500.00,
            "Description": "Consultoria dezembro",
            "DistributionCombination": "01-000-4100-0000-000",
        }
    ],
}

try:
    criada = client.post("invoices", fatura)
    print("Fatura criada:", criada.get("InvoiceId"), criada.get("InvoiceNumber"))
except FusionError as e:
    # O Fusion devolve a mensagem de validação no corpo: logue tudo.
    print("Falhou:", e.status)
    print(e.body)
    raise SystemExit(1)

print(json.dumps(criada, indent=2, ensure_ascii=False)[:2000])
