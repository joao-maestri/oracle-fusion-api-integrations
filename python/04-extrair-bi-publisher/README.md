# Extrair dados por BI Publisher (Python)

Executa um relatório BI Publisher pelo serviço SOAP `ExternalReportWSSService` (`runReport`) e salva o CSV. É o jeito mais rápido de extrair volume: o SQL fica no Data Model.

```bash
pip install -r requirements.txt
export FUSION_BASE_URL=https://sua-instancia.fa.ocs.oraclecloud.com
export FUSION_USERNAME=usuario.integracao
export FUSION_PASSWORD=********
python extrair_bi_publisher.py

python -m unittest discover -s tests -v   # testes com servidor falso local
```

Crie antes o Data Model e o relatório no Fusion (ex.: `/Custom/Integracoes/FaturasAbertas.xdo`).
