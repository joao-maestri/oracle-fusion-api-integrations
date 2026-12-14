"""Carga em massa (FBDI) e acompanhamento de jobs ESS via REST erpintegrations.

Fluxo: monta o ZIP com o(s) CSV(s) do template FBDI -> envia com importBulkData
-> acompanha o job ESS até terminar. Tudo por código, sem OIC.
"""

from __future__ import annotations

import base64
import io
import time
import zipfile

from .client import FusionClient

STATUS_FINAIS = {"SUCCEEDED", "WARNING", "ERROR", "CANCELED", "EXPIRED"}


def montar_zip(arquivos: dict[str, bytes | str]) -> bytes:
    """Monta o ZIP do FBDI a partir de {nome_do_csv: conteúdo}."""
    buf = io.BytesIO()
    with zipfile.ZipFile(buf, "w", zipfile.ZIP_DEFLATED) as zf:
        for nome, conteudo in arquivos.items():
            zf.writestr(nome, conteudo.encode("utf-8") if isinstance(conteudo, str) else conteudo)
    return buf.getvalue()


def importar_bulk(
    client: FusionClient,
    zip_bytes: bytes,
    nome_arquivo: str,
    document_account: str,
    job_name: str,
    parameter_list: str,
    callback_url: str | None = None,
    notification_code: str = "10",
) -> str:
    """Chama a operação importBulkData e devolve o RequestId do job ESS."""
    corpo = {
        "OperationName": "importBulkData",
        "DocumentContent": base64.b64encode(zip_bytes).decode("ascii"),
        "ContentType": "zip",
        "FileName": nome_arquivo,
        "DocumentAccount": document_account,
        "JobName": job_name,
        "ParameterList": parameter_list,
        "NotificationCode": notification_code,
    }
    if callback_url:
        corpo["CallbackURL"] = callback_url
    resp = client.post("erpintegrations", corpo)
    return str(resp["ReqstId"])


def status_job(client: FusionClient, request_id: str) -> str:
    """Consulta o status de um job ESS (finder ESSJobStatusRF)."""
    resp = client.get("erpintegrations", finder=f"ESSJobStatusRF;requestId={request_id}", onlyData="true")
    itens = resp.get("items", [])
    return itens[0]["RequestStatus"] if itens else "UNKNOWN"


def aguardar_job(client: FusionClient, request_id: str, intervalo: float = 15, timeout: float = 3600) -> str:
    """Espera o job ESS terminar e devolve o status final."""
    limite = time.time() + timeout
    while True:
        status = status_job(client, request_id)
        if status in STATUS_FINAIS:
            return status
        if time.time() > limite:
            raise TimeoutError(f"Job {request_id} ainda em {status} depois de {timeout}s")
        time.sleep(intervalo)


def baixar_saida_job(client: FusionClient, request_id: str, file_type: str = "log") -> bytes:
    """Baixa o log ou a saída de um job ESS (operação downloadESSJobExecutionDetails)."""
    corpo = {
        "OperationName": "downloadESSJobExecutionDetails",
        "ReqstId": request_id,
        "FileType": file_type,
    }
    resp = client.post("erpintegrations", corpo)
    return base64.b64decode(resp.get("DocumentContent") or "")
