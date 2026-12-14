"""Testes contra um servidor falso local que imita as respostas do Fusion.

Não precisam de instância real: validam paginação, retry, payloads de FBDI e
leitura da resposta do BI Publisher.
"""

import base64
import io
import json
import threading
import unittest
import zipfile
from http.server import BaseHTTPRequestHandler, HTTPServer
from urllib.parse import parse_qs, urlparse

from fusion_client import FusionClient, FusionConfig, FusionError, bip, erp

FORNECEDORES = [{"SupplierId": i, "Supplier": f"Fornecedor {i}"} for i in range(1, 8)]


class FusionFalso(BaseHTTPRequestHandler):
    recebidos: list = []
    falhas_restantes = 0

    def log_message(self, *a):
        pass

    def _json(self, status, corpo):
        dados = json.dumps(corpo).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(dados)))
        self.end_headers()
        self.wfile.write(dados)

    def do_GET(self):
        url = urlparse(self.path)
        qs = {k: v[0] for k, v in parse_qs(url.query).items()}
        FusionFalso.recebidos.append(("GET", url.path, qs, self.headers.get("Authorization")))
        if url.path.endswith("/suppliers"):
            if FusionFalso.falhas_restantes:
                FusionFalso.falhas_restantes -= 1
                self.send_response(503)
                self.send_header("Retry-After", "0")
                self.send_header("Content-Length", "0")
                self.end_headers()
                return
            lim, off = int(qs["limit"]), int(qs["offset"])
            pagina = FORNECEDORES[off : off + lim]
            self._json(200, {"items": pagina, "count": len(pagina), "hasMore": off + lim < len(FORNECEDORES)})
        elif url.path.endswith("/erpintegrations"):
            self._json(200, {"items": [{"RequestStatus": "SUCCEEDED"}]})
        else:
            self._json(404, {"erro": "nao encontrado"})

    def do_POST(self):
        tamanho = int(self.headers.get("Content-Length", 0))
        corpo = self.rfile.read(tamanho)
        FusionFalso.recebidos.append(("POST", self.path, corpo, self.headers.get("Content-Type")))
        if self.path.endswith("/invoices"):
            self._json(400, {"detail": "Supplier invalido"})
        elif self.path.endswith("/erpintegrations"):
            self._json(201, {"ReqstId": "987654"})
        elif self.path.endswith("ExternalReportWSSService"):
            csv64 = base64.b64encode(b"ID,VALOR\n1,10.5\n").decode()
            xml = (
                '<env:Envelope xmlns:env="http://www.w3.org/2003/05/soap-envelope"><env:Body>'
                '<ns2:runReportResponse xmlns:ns2="http://xmlns.oracle.com/oxp/service/PublicReportService">'
                f"<ns2:runReportReturn><ns2:reportBytes>{csv64}</ns2:reportBytes></ns2:runReportReturn>"
                "</ns2:runReportResponse></env:Body></env:Envelope>"
            ).encode()
            self.send_response(200)
            self.send_header("Content-Type", "application/soap+xml")
            self.send_header("Content-Length", str(len(xml)))
            self.end_headers()
            self.wfile.write(xml)
        else:
            self._json(404, {})


class TestFusionClient(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.srv = HTTPServer(("127.0.0.1", 0), FusionFalso)
        threading.Thread(target=cls.srv.serve_forever, daemon=True).start()
        cls.base = f"http://127.0.0.1:{cls.srv.server_port}"

    @classmethod
    def tearDownClass(cls):
        cls.srv.shutdown()

    def setUp(self):
        FusionFalso.recebidos = []
        FusionFalso.falhas_restantes = 0
        self.client = FusionClient(FusionConfig(self.base, "usuario", "senha", max_retries=2))
        self.client.session.trust_env = False

    def test_paginacao_percorre_todas_as_paginas(self):
        itens = list(self.client.paginate("suppliers", limit=3))
        self.assertEqual([f["SupplierId"] for f in itens], list(range(1, 8)))
        offsets = [r[2]["offset"] for r in FusionFalso.recebidos]
        self.assertEqual(offsets, ["0", "3", "6"])
        self.assertTrue(FusionFalso.recebidos[0][3].startswith("Basic "))

    def test_retry_em_503(self):
        FusionFalso.falhas_restantes = 2
        itens = list(self.client.paginate("suppliers", limit=100))
        self.assertEqual(len(itens), 7)

    def test_erro_traz_corpo_do_fusion(self):
        with self.assertRaises(FusionError) as ctx:
            self.client.post("invoices", {"InvoiceNumber": "X"})
        self.assertEqual(ctx.exception.status, 400)
        self.assertIn("Supplier invalido", ctx.exception.body)

    def test_fbdi_monta_payload_e_le_status(self):
        zip_bytes = erp.montar_zip({"ApInvoicesInterface.csv": "1,BU Exemplo\n"})
        req_id = erp.importar_bulk(self.client, zip_bytes, "carga.zip", "fin$/payables$/import$", "/job,APXIIMPT", "#NULL")
        self.assertEqual(req_id, "987654")
        _, _, corpo, ctype = FusionFalso.recebidos[-1]
        payload = json.loads(corpo)
        self.assertEqual(payload["OperationName"], "importBulkData")
        self.assertIn("resourceitem+json", ctype)
        with zipfile.ZipFile(io.BytesIO(base64.b64decode(payload["DocumentContent"]))) as zf:
            self.assertEqual(zf.read("ApInvoicesInterface.csv"), b"1,BU Exemplo\n")
        self.assertEqual(erp.aguardar_job(self.client, req_id, intervalo=0), "SUCCEEDED")

    def test_bi_publisher_devolve_csv(self):
        csv = bip.executar_relatorio(self.client, "/Custom/Teste.xdo", {"P_DATA": "2026-12-01"})
        self.assertEqual(csv, b"ID,VALOR\n1,10.5\n")
        _, _, corpo, ctype = FusionFalso.recebidos[-1]
        self.assertIn(b"<pub:reportAbsolutePath>/Custom/Teste.xdo</pub:reportAbsolutePath>", corpo)
        self.assertIn(b"<pub:name>P_DATA</pub:name>", corpo)
        self.assertIn("soap+xml", ctype)

    def test_exige_credenciais(self):
        with self.assertRaises(ValueError):
            FusionClient(FusionConfig(self.base))


if __name__ == "__main__":
    unittest.main()
