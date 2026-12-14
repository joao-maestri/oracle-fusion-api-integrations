# Criar fatura AP (Java)

Cria uma fatura de Contas a Pagar pela API REST `/invoices`. Se o Fusion recusar, o erro traz o corpo da resposta para facilitar o ajuste.

```bash
export FUSION_BASE_URL=https://sua-instancia.fa.ocs.oraclecloud.com
export FUSION_USERNAME=usuario.integracao
export FUSION_PASSWORD=********
mvn -q compile exec:java      # roda CriarFaturaAp

mvn test                      # testes com servidor falso local
```

Os dados são fictícios: ajuste Business Unit, fornecedor, site e combinação contábil para os da sua instância.
