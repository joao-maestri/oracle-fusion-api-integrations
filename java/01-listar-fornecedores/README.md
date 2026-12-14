# Listar fornecedores (Java)

Lista os fornecedores ativos pela API REST `/suppliers`, com paginação automática (`limit`/`offset`/`hasMore`) e retry em 429/5xx.

```bash
export FUSION_BASE_URL=https://sua-instancia.fa.ocs.oraclecloud.com
export FUSION_USERNAME=usuario.integracao
export FUSION_PASSWORD=********
mvn -q compile exec:java      # roda ListarFornecedores

mvn test                      # testes com servidor falso local
```

