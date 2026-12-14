# Listar fornecedores (Python)

Lista os fornecedores ativos pela API REST `/suppliers`, com paginação automática (`limit`/`offset`/`hasMore`) e retry em 429/5xx.

```bash
pip install -r requirements.txt
export FUSION_BASE_URL=https://sua-instancia.fa.ocs.oraclecloud.com
export FUSION_USERNAME=usuario.integracao
export FUSION_PASSWORD=********
python listar_fornecedores.py > fornecedores.csv

python -m unittest discover -s tests -v   # testes com servidor falso local
```

