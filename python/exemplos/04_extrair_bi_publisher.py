"""Extrai dados em volume por um relatório BI Publisher.

Crie no Fusion um Data Model com o seu SQL e um relatório em
/Custom/Integracoes/. Depois chame por código e receba o CSV.
"""

from pathlib import Path

from fusion_client import FusionClient, FusionConfig, bip

client = FusionClient(FusionConfig.from_env())

csv_bytes = bip.executar_relatorio(
    client,
    "/Custom/Integracoes/FaturasAbertas.xdo",
    parametros={"P_DATA_DE": "2026-12-01", "P_DATA_ATE": "2026-12-31"},
    formato="csv",
)
Path("faturas_abertas.csv").write_bytes(csv_bytes)
print(f"{len(csv_bytes)} bytes salvos em faturas_abertas.csv")
