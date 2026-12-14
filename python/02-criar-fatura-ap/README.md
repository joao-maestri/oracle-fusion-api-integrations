# Criar fatura AP (Python)

Cria uma fatura de Contas a Pagar pela API REST `/invoices`. Se o Fusion recusar, o erro traz o corpo da resposta para facilitar o ajuste.

```bash
pip install -r requirements.txt
export FUSION_BASE_URL=https://sua-instancia.fa.ocs.oraclecloud.com
export FUSION_USERNAME=usuario.integracao
export FUSION_PASSWORD=********
python criar_fatura_ap.py

python -m unittest discover -s tests -v   # testes com servidor falso local
```

Os dados são fictícios: ajuste Business Unit, fornecedor, site e combinação contábil para os da sua instância.
