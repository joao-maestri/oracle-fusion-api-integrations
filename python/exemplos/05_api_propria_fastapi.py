"""A sua própria API na frente do Fusion: o papel que o OIC faria, sem o OIC.

Os sistemas internos chamam ESTA API (contrato simples e estável, do jeito que
você quiser), e ela conversa com o Fusion. Aqui você põe validação, regras de
negócio, cache, fila, log, o que precisar. Sem limite de mensagens e sem pagar
por conexão.

Rodar:
    pip install -r requirements-api.txt
    python exemplos/05_api_propria_fastapi.py
    abra http://localhost:8000/docs
"""


from datetime import date

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field

from fusion_client import FusionClient, FusionConfig, FusionError

app = FastAPI(title="API de Integração Fusion", version="1.0")
_client: FusionClient | None = None


def fusion() -> FusionClient:
    global _client
    if _client is None:
        _client = FusionClient(FusionConfig.from_env())
    return _client


class LinhaFatura(BaseModel):
    valor: float = Field(gt=0)
    descricao: str
    conta_contabil: str


class NovaFatura(BaseModel):
    numero: str
    fornecedor: str
    site: str
    unidade_negocio: str
    data: date
    moeda: str = "BRL"
    linhas: list[LinhaFatura]


def para_fusion(f: NovaFatura) -> dict:
    """Traduz o contrato da SUA API para o payload do Fusion."""
    return {
        "InvoiceNumber": f.numero,
        "InvoiceCurrency": f.moeda,
        "InvoiceAmount": round(sum(l.valor for l in f.linhas), 2),
        "InvoiceDate": f.data.isoformat(),
        "BusinessUnit": f.unidade_negocio,
        "Supplier": f.fornecedor,
        "SupplierSite": f.site,
        "invoiceLines": [
            {
                "LineNumber": i,
                "LineType": "Item",
                "LineAmount": l.valor,
                "Description": l.descricao,
                "DistributionCombination": l.conta_contabil,
            }
            for i, l in enumerate(f.linhas, start=1)
        ],
    }


@app.get("/fornecedores")
def listar_fornecedores(nome: str | None = None, limite: int = 100):
    q = f"Supplier LIKE '%{nome.replace(chr(39), '')}%'" if nome else None
    itens = []
    for f in fusion().paginate("suppliers", q=q, fields="SupplierId,Supplier,SupplierNumber", limit=100):
        itens.append({"id": f["SupplierId"], "nome": f["Supplier"], "numero": f.get("SupplierNumber")})
        if len(itens) >= limite:
            break
    return itens


@app.post("/faturas", status_code=201)
def criar_fatura(fatura: NovaFatura):
    try:
        criada = fusion().post("invoices", para_fusion(fatura))
    except FusionError as e:
        raise HTTPException(status_code=502, detail={"fusion_status": e.status, "fusion_body": e.body[:1000]})
    return {"invoice_id": criada.get("InvoiceId"), "numero": criada.get("InvoiceNumber")}


if __name__ == "__main__":
    import uvicorn

    uvicorn.run(app, host="0.0.0.0", port=8000)
