"""Lista fornecedores ativos com paginação automática.

Uso:
    export FUSION_BASE_URL=https://sua-instancia.fa.ocs.oraclecloud.com
    export FUSION_USERNAME=usuario.integracao
    export FUSION_PASSWORD=...
    python exemplos/01_listar_fornecedores.py
"""

import csv
import sys

from fusion_client import FusionClient, FusionConfig

client = FusionClient(FusionConfig.from_env())

escritor = csv.writer(sys.stdout)
escritor.writerow(["SupplierId", "Supplier", "SupplierNumber", "TaxpayerId"])

for f in client.paginate(
    "suppliers",
    q="Status='ACTIVE'",
    fields="SupplierId,Supplier,SupplierNumber,TaxpayerId",
    limit=500,
):
    escritor.writerow([f.get("SupplierId"), f.get("Supplier"), f.get("SupplierNumber"), f.get("TaxpayerId")])
