# API própria na frente do Fusion (Python)

O centro da ideia do repositório: os seus sistemas chamam a **sua** API, com contrato simples, e ela conversa com o Fusion. Validação, regra de negócio, retry e log ficam no seu código, sem OIC.

- `GET /fornecedores`: lista fornecedores
- `POST /faturas`: recebe a fatura no seu formato e cria no Fusion

```bash
pip install -r requirements.txt
export FUSION_BASE_URL=https://sua-instancia.fa.ocs.oraclecloud.com
export FUSION_USERNAME=usuario.integracao
export FUSION_PASSWORD=********
python api_propria.py          # abra http://localhost:8000/docs

python -m unittest discover -s tests -v   # testes com servidor falso local
```

Python usa FastAPI. Java usa só o `HttpServer` do JDK.
