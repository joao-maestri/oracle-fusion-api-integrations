"""Cliente HTTP para as APIs REST do Oracle Fusion Cloud ERP.

Faz o que o OIC faria por você, mas em código seu:
- autenticação (Basic ou OAuth 2.0 client credentials)
- paginação (limit/offset/hasMore)
- retry com backoff em 429 e 5xx
- erros com a resposta do Fusion para facilitar o debug
"""

from __future__ import annotations

import logging
import os
import time
from dataclasses import dataclass
from typing import Any, Iterator

import requests

log = logging.getLogger(__name__)

REST_VERSION = "11.13.18.05"
RETRY_STATUS = {429, 500, 502, 503, 504}


class FusionError(RuntimeError):
    """Erro devolvido pelo Fusion, com status, corpo e URL."""

    def __init__(self, status: int, body: str, url: str):
        super().__init__(f"Fusion respondeu {status} em {url}: {body[:500]}")
        self.status = status
        self.body = body
        self.url = url


@dataclass
class FusionConfig:
    """Configuração de acesso. Nunca coloque credenciais no código: use variáveis de ambiente."""

    base_url: str
    username: str | None = None
    password: str | None = None
    token_url: str | None = None
    client_id: str | None = None
    client_secret: str | None = None
    scope: str | None = None
    timeout: int = 60
    max_retries: int = 3

    @classmethod
    def from_env(cls) -> "FusionConfig":
        return cls(
            base_url=os.environ["FUSION_BASE_URL"].rstrip("/"),
            username=os.getenv("FUSION_USERNAME"),
            password=os.getenv("FUSION_PASSWORD"),
            token_url=os.getenv("FUSION_TOKEN_URL"),
            client_id=os.getenv("FUSION_CLIENT_ID"),
            client_secret=os.getenv("FUSION_CLIENT_SECRET"),
            scope=os.getenv("FUSION_SCOPE"),
            timeout=int(os.getenv("FUSION_TIMEOUT", "60")),
            max_retries=int(os.getenv("FUSION_MAX_RETRIES", "3")),
        )


class _OAuthToken:
    """Busca e guarda em cache um token OAuth 2.0 (client credentials) do IAM/IDCS."""

    def __init__(self, cfg: FusionConfig, session: requests.Session):
        self._cfg = cfg
        self._session = session
        self._token: str | None = None
        self._expira_em = 0.0

    def get(self) -> str:
        if self._token and time.time() < self._expira_em - 60:
            return self._token
        resp = self._session.post(
            self._cfg.token_url,
            data={"grant_type": "client_credentials", "scope": self._cfg.scope or ""},
            auth=(self._cfg.client_id, self._cfg.client_secret),
            timeout=self._cfg.timeout,
        )
        if resp.status_code != 200:
            raise FusionError(resp.status_code, resp.text, self._cfg.token_url)
        dados = resp.json()
        self._token = dados["access_token"]
        self._expira_em = time.time() + int(dados.get("expires_in", 3600))
        return self._token


class FusionClient:
    """Cliente para fscmRestApi (ERP/SCM) e serviços SOAP do Fusion."""

    def __init__(self, cfg: FusionConfig, session: requests.Session | None = None):
        self.cfg = cfg
        self.session = session or requests.Session()
        self._oauth = _OAuthToken(cfg, self.session) if cfg.token_url else None
        if not self._oauth and not (cfg.username and cfg.password):
            raise ValueError("Informe usuário/senha (Basic) ou token_url/client_id/client_secret (OAuth).")

    # ---------- URLs ----------
    def rest_url(self, recurso: str) -> str:
        return f"{self.cfg.base_url}/fscmRestApi/resources/{REST_VERSION}/{recurso.lstrip('/')}"

    # ---------- autenticação ----------
    def auth_headers(self) -> dict[str, str]:
        if self._oauth:
            return {"Authorization": f"Bearer {self._oauth.get()}"}
        return {}

    def _auth(self):
        return None if self._oauth else (self.cfg.username, self.cfg.password)

    # ---------- requisição com retry ----------
    def request(self, metodo: str, url: str, **kwargs: Any) -> requests.Response:
        headers = {**self.auth_headers(), **kwargs.pop("headers", {})}
        tentativa = 0
        while True:
            resp = self.session.request(
                metodo, url, headers=headers, auth=self._auth(), timeout=self.cfg.timeout, **kwargs
            )
            if resp.status_code < 400:
                return resp
            if resp.status_code in RETRY_STATUS and tentativa < self.cfg.max_retries:
                espera = float(resp.headers.get("Retry-After", 2 ** tentativa))
                log.warning("Fusion %s em %s, tentando de novo em %.1fs", resp.status_code, url, espera)
                time.sleep(espera)
                tentativa += 1
                continue
            raise FusionError(resp.status_code, resp.text, url)

    # ---------- atalhos REST ----------
    def get(self, recurso: str, **params: Any) -> dict:
        return self.request("GET", self.rest_url(recurso), params=params).json()

    def post(self, recurso: str, corpo: dict) -> dict:
        return self.request(
            "POST",
            self.rest_url(recurso),
            json=corpo,
            headers={"Content-Type": "application/vnd.oracle.adf.resourceitem+json"},
        ).json()

    def patch(self, recurso: str, corpo: dict) -> dict:
        return self.request(
            "PATCH",
            self.rest_url(recurso),
            json=corpo,
            headers={"Content-Type": "application/vnd.oracle.adf.resourceitem+json"},
        ).json()

    def paginate(
        self,
        recurso: str,
        q: str | None = None,
        fields: str | None = None,
        limit: int = 500,
        **extra: Any,
    ) -> Iterator[dict]:
        """Percorre todas as páginas de um recurso REST (limit/offset/hasMore)."""
        offset = 0
        while True:
            params = {"limit": limit, "offset": offset, "onlyData": "true", **extra}
            if q:
                params["q"] = q
            if fields:
                params["fields"] = fields
            pagina = self.get(recurso, **params)
            itens = pagina.get("items", [])
            yield from itens
            if not pagina.get("hasMore"):
                return
            offset += len(itens)
