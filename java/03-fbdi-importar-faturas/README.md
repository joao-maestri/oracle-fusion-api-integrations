# Importar faturas por FBDI (Java)

Carga em massa: monta o ZIP com os CSVs do template FBDI de Payables, envia pelo `erpintegrations` (`importBulkData`) e acompanha o job ESS até terminar.

```bash
export FUSION_BASE_URL=https://sua-instancia.fa.ocs.oraclecloud.com
export FUSION_USERNAME=usuario.integracao
export FUSION_PASSWORD=********
mvn -q compile exec:java      # roda ImportarFaturasFbdi

mvn test                      # testes com servidor falso local
```

Confira a ordem do `ParameterList` do job *Import Payables Invoices* na sua versão do Fusion e ajuste.
