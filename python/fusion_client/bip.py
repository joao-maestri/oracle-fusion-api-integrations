"""Extração de dados por relatório BI Publisher (ExternalReportWSSService.runReport).

É o jeito mais rápido de tirar volume grande do Fusion: você escreve o SQL no
Data Model do BIP e chama o relatório por código. Sem OIC.
"""

from __future__ import annotations

import base64
import xml.etree.ElementTree as ET
from xml.sax.saxutils import escape

from .client import FusionClient

SERVICO = "/xmlpserver/services/ExternalReportWSSService"
NS_PUB = "http://xmlns.oracle.com/oxp/service/PublicReportService"


def montar_envelope(caminho_relatorio: str, parametros: dict[str, str] | None = None, formato: str = "csv") -> str:
    itens = "".join(
        f"<pub:item><pub:name>{escape(nome)}</pub:name>"
        f"<pub:values><pub:item>{escape(str(valor))}</pub:item></pub:values></pub:item>"
        for nome, valor in (parametros or {}).items()
    )
    return (
        '<soap:Envelope xmlns:soap="http://www.w3.org/2003/05/soap-envelope" '
        f'xmlns:pub="{NS_PUB}">'
        "<soap:Header/><soap:Body><pub:runReport><pub:reportRequest>"
        f"<pub:attributeFormat>{escape(formato)}</pub:attributeFormat>"
        "<pub:flattenXML>false</pub:flattenXML>"
        f"<pub:parameterNameValues>{itens}</pub:parameterNameValues>"
        f"<pub:reportAbsolutePath>{escape(caminho_relatorio)}</pub:reportAbsolutePath>"
        "<pub:sizeOfDataChunkDownload>-1</pub:sizeOfDataChunkDownload>"
        "</pub:reportRequest><pub:appParams></pub:appParams></pub:runReport></soap:Body></soap:Envelope>"
    )


def executar_relatorio(
    client: FusionClient, caminho_relatorio: str, parametros: dict[str, str] | None = None, formato: str = "csv"
) -> bytes:
    """Executa um relatório BIP e devolve o arquivo gerado (CSV, XML, XLSX...)."""
    resp = client.request(
        "POST",
        client.cfg.base_url + SERVICO,
        data=montar_envelope(caminho_relatorio, parametros, formato).encode("utf-8"),
        headers={"Content-Type": "application/soap+xml; charset=UTF-8"},
    )
    raiz = ET.fromstring(resp.content)
    no = raiz.find(f".//{{{NS_PUB}}}reportBytes")
    if no is None or not (no.text or "").strip():
        raise ValueError("Resposta do BIP sem reportBytes")
    return base64.b64decode(no.text)
