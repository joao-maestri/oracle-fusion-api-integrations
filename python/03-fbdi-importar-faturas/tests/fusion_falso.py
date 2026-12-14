"""Servidor falso local que imita as respostas do Oracle Fusion, só para testes."""

import base64
import json
import threading
from http.server import BaseHTTPRequestHandler, HTTPServer
from urllib.parse import parse_qs, urlparse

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
        corpo = self.rfile.read(int(self.headers.get("Content-Length", 0)))
        FusionFalso.recebidos.append(("POST", self.path, corpo, self.headers.get("Content-Type")))
        if self.path.endswith("/invoices"):
            if b"INVALIDO" in corpo:
                self._json(400, {"detail": "Supplier invalido"})
            else:
                self._json(201, {"InvoiceId": 300000123, "InvoiceNumber": json.loads(corpo)["InvoiceNumber"]})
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


def subir():
    """Sobe o servidor falso numa porta livre e devolve (servidor, url_base)."""
    srv = HTTPServer(("127.0.0.1", 0), FusionFalso)
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    return srv, f"http://127.0.0.1:{srv.server_port}"


def novo_client(base):
    from fusion_client import FusionClient, FusionConfig

    FusionFalso.recebidos = []
    FusionFalso.falhas_restantes = 0
    client = FusionClient(FusionConfig(base, "usuario", "senha", max_retries=2))
    client.session.trust_env = False
    return client
