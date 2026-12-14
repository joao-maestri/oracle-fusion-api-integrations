# Oracle Fusion API Integrations (sem OIC)

Exemplos em **Java** e **Python** para integrar com o **Oracle Fusion Cloud ERP** direto nas APIs REST e SOAP, **sem usar o Oracle Integration Cloud (OIC)**.

A ideia é simples: o OIC não é obrigatório. As APIs do Fusion são públicas, documentadas e suportadas pela Oracle. Com código próprio você tem a integração do seu jeito, versionada no Git, testada e sem teto.

> Repositório de estudo e portfólio. Todos os dados, nomes e endpoints são **fictícios**.

---

## Por que não OIC?

Muita gente quer usar a própria API, mas fica com receio porque a Oracle empurra o OIC como "o jeito certo". Não precisa.

| | OIC | API própria (este repositório) |
|---|---|---|
| Custo | Licença por pacote de mensagens/hora | O custo do servidor onde você roda |
| Limites | Tamanho de payload, timeout e volume do pacote contratado | Os que você definir |
| Lógica de negócio | Mapeamentos visuais, que ficam difíceis quando a regra cresce | Código: qualquer regra, biblioteca ou banco |
| Versionamento | Exportar/importar `.iar` | Git, pull request, code review |
| Testes | Manuais, na própria instância | Testes automatizados, CI/CD |
| Onde roda | Só na nuvem da Oracle | Onde você quiser: VM, container, Kubernetes, serverless |
| Dependência | Fica preso ao modelo da Oracle | Padrões abertos: HTTP, JSON, OAuth |

O que o OIC faz por baixo é o mesmo que este código faz: autentica, chama REST/SOAP do Fusion, pagina, trata erro e repete quando falha. Isso cabe em poucas centenas de linhas.

### Quando o OIC ainda pode fazer sentido
Para ser justo: se o time não tem quem programe, ou se a empresa já paga o OIC e só precisa de integrações simples com adaptadores prontos, ele resolve. Para todo o resto, uma API própria dá mais controle.

---

## O que tem aqui

Duas pastas, uma por linguagem. Cada uma tem cinco exemplos, cada exemplo na sua pasta, e cada pasta roda sozinha (tem o próprio cliente, dependências e testes).

```
java/
  01-listar-fornecedores/      GET  /suppliers com paginação e retry
  02-criar-fatura-ap/          POST /invoices
  03-fbdi-importar-faturas/    carga em massa FBDI (erpintegrations / importBulkData)
  04-extrair-bi-publisher/     extração por relatório BI Publisher (runReport)
  05-api-propria/              sua API na frente do Fusion (só JDK)
python/
  01-listar-fornecedores/
  02-criar-fatura-ap/
  03-fbdi-importar-faturas/
  04-extrair-bi-publisher/
  05-api-propria/              sua API na frente do Fusion (FastAPI)
```

O exemplo 5 é o centro da ideia: os seus sistemas chamam a **sua** API, com um contrato simples e estável, e ela conversa com o Fusion. Validação, regra de negócio, cache, fila e log ficam no seu código.

```
Sistemas internos ──> Sua API (Python/Java) ──> Oracle Fusion REST / SOAP
                         │
                         ├─ validação e regras de negócio
                         ├─ retry, log, monitoração
                         └─ sem OIC no meio
```

---

## APIs do Fusion usadas

- **REST** `https://<instancia>/fscmRestApi/resources/11.13.18.05/<recurso>`
  - `suppliers`, `invoices`: consulta e criação com JSON
  - paginação por `limit`, `offset` e `hasMore`; filtro por `q`; campos por `fields`; `onlyData=true`
- **FBDI** pelo REST `erpintegrations`
  - `importBulkData`: envia o ZIP (base64) e dispara o job ESS de importação
  - `ESSJobStatusRF`: acompanha o status do job
- **BI Publisher** SOAP `/xmlpserver/services/ExternalReportWSSService` (`runReport`)
  - o jeito mais rápido de extrair volume: o SQL fica no Data Model e você recebe CSV

### Autenticação
- **Basic**: usuário de integração com os papéis necessários (bom para começar).
- **OAuth 2.0 client credentials**: aplicação confidencial no OCI IAM / IDCS; o cliente busca o token e guarda em cache até expirar.

Credenciais só por variável de ambiente. Veja `.env.example`.

---

## Como rodar

Entre na pasta do exemplo e siga o README dela. Em resumo:

```bash
export FUSION_BASE_URL=https://sua-instancia.fa.ocs.oraclecloud.com
export FUSION_USERNAME=usuario.integracao
export FUSION_PASSWORD=********

# Python (3.10+)
cd python/01-listar-fornecedores
pip install -r requirements.txt
python listar_fornecedores.py

# Java (17+, Maven)
cd java/01-listar-fornecedores
mvn -q compile exec:java
```

---

## Status e testes

- O código segue a documentação pública das APIs REST e SOAP do Oracle Fusion Cloud ERP.
- Compila e passa nos testes automatizados de cada pasta (Python e Java), que rodam contra um **servidor falso local** que imita as respostas do Fusion (paginação, erro 400, retry em 503, FBDI, BI Publisher e a API própria).
- **Ainda não foi executado contra uma instância real do Fusion.** Antes de usar em produção, valide na sua instância: nomes de Business Unit, fornecedor, site, combinação contábil, ordem do `ParameterList` do job de importação e caminho do relatório BIP.

Contribuições e sugestões são bem-vindas.

## Licença
MIT
