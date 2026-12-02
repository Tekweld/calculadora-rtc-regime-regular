# Contrato da API da Receita (calculadora-rtc-regime-regular)

Resumo para o sistema **boxer-precificacao-2027**. Fonte: README, `docs/exemplos.md`, controllers e DTOs em `src/main/java/br/gov/serpro/rtc/api`.

> **Status da validação:** o contrato abaixo foi **lido do código**. A API **ainda não foi executada** neste ambiente (falta Java 25; ver "Pré-requisitos e bloqueios"). Os exemplos de resposta vêm do `docs/exemplos.md` da Receita, não de uma execução nossa.

## Pré-requisitos e bloqueios

| Item | Exigido | Neste ambiente |
|---|---|---|
| Java | 25 (`maven.compiler.release=25`, Spring Boot 4.1.2) | **21.0.13 — falha em `release version 25 not supported`** |
| Maven | Wrapper (`mvnw`) baixa o 3.9.5 | OK (Maven Central acessível) |
| Banco SQLite | gerado via Flyway | **OK** — `calculadora/db/calculadora-pro.db` (5,6 MB, 74 migrações, última V0074 de 26/11/2026) |
| Download de JDK | Adoptium etc. | Bloqueado pelo proxy (HTTP 403) |

Comandos (raiz do repositório):

```bash
mkdir -p ./calculadora/db
./mvnw flyway:migrate -Dflyway.configFiles=./flyway/flyway-pro.conf --batch-mode --errors
./mvnw spring-boot:run -Dspring-boot.run.profiles=offline   # exige Java 25
```

Base URL: `http://localhost:8080/api` (context-path `/api`). Swagger: `/api/swagger-ui.html`. Sem autenticação (`permitAll`), sessão stateless, CSRF desabilitado.

## Endpoints principais (prefixo `/api/calculadora`)

| Função | Endpoint |
|---|---|
| Cálculo (falha no primeiro erro, HTTP 422) | `POST /regime-geral` |
| Cálculo com observabilidade (erro por item, HTTP 200) | `POST /observabilidade/regime-geral` |
| Descrição de código de erro | `GET /observabilidade/erros?codigo=REG-011` |
| Base de cálculo unificada NF-e/NFC-e | `POST /base-calculo/base-calculo-unificada` |
| Base de cálculo unificada NFS-e | `POST /base-calculo/base-calculo-unificada-nfse` |
| XML (gerar/validar) | `POST /xml/generate?tipo=nfe`, `POST /xml/validate?tipo=nfe&subtipo=grupo` |

### Dados abertos (`/dados-abertos/...`, todos GET; quase todos exigem `data=AAAA-MM-DD`)

`/ncm?ncm=&data=`, `/ncm/vigentes?data=`, `/nbs?nbs=&data=`, `/situacoes-tributarias/cbs-ibs?data=`,
`/classificacoes-tributarias/cbs-ibs?data=`, `/classificacoes-tributarias/cbs-ibs/{cst}?data=`,
`/classificacoes-tributarias/cbs-ibs/class-trib/{cClassTrib}?data=`,
`/classificacoes-tributarias/ncm-aplicavel?cClassTrib=&ncm=&dataOcorrenciaFatoGerador=`,
`/fundamentacoes-legais?data=`, `/aliquota-uniao?data=`, `/aliquota-uf?codigoUf=&data=`,
`/aliquota-municipio?codigoMunicipio=&data=`, `/ufs`, `/ufs/municipios?siglaUf=`, `/versao`.

## Request: `POST /regime-geral`

`Content-Type: application/json`.

**Operação (`OperacaoInput`)**

| Campo | Obrig. | Regra |
|---|---|---|
| `id` | sim | identificador do ROC (string) |
| `versao` | sim | versão do ROC (ex.: `1.0.0`) |
| `dhFatoGerador` | sim* | data/hora com offset (`2027-03-10T10:00:00-03:00`). `dataHoraEmissao` é obsoleto. *Sem nenhum dos dois → erro de data não informada |
| `municipio` | sim | código IBGE, 0–9999999 |
| `uf` | não | sigla, 2 caracteres |
| `tpDoc` | não | modelo do DF-e (55 = NF-e, 65 = NFC-e); se informado, valida vigência e vínculo com a classificação |
| `gCompraGov` | não | compra governamental |
| `itens` | sim | lista não vazia |

**Item (`ItemOperacaoInput`)**

| Campo | Obrig. | Regra |
|---|---|---|
| `numero` | sim | 1–9999999 |
| `ncm` ou `nbs` | um dos dois | nunca os dois (REG-001) |
| `cst` | sim | 3 dígitos |
| `cClassTrib` | sim | 6 dígitos |
| `baseCalculo` | condicional | obrigatória sem `impostoSeletivo` e sem `gComponentesBC`; até 13 inteiros e 2 decimais |
| `quantidade`, `unidade` | não | quantidade até 11 inteiros e 4 decimais |
| `impostoSeletivo` | condicional | exigido/proibido conforme a classificação (REG-013/014) |
| `tributacaoRegular` | condicional | exigido por certas situações tributárias (REG-009) |
| `gComponentesBC` | não | calcula/valida a base automaticamente |
| `aliquotasNominais` | **sim a partir de 01/01/2027; proibido antes** | ver abaixo |

**`aliquotasNominais`** (percentuais, 0–100, até 4 decimais): `cbs`, `ibsEstadual`, `ibsMunicipal`, `impostoSeletivo{adValorem, adRem}`.

> **Ponto crítico para a Boxer:** a tabela `ALIQUOTA_REFERENCIA` do banco só tem vigência de **2026** (CBS 0,9%, IBS UF 0,1%…). Para 2027 a API **não fornece** a alíquota: ela deve ser enviada em `aliquotasNominais`, e o cálculo sai como `CALCULO_SIMULADO` (header `x-warning-dados-simulados`). Ou seja, os valores de 2027 (CBS 11,2% ou 11,3%, IBS 0,1%) precisam vir de **configuração do sistema** (tabela editável por admin), não do código — e a confirmação pelo Senado/contador é pendência tributária.

## Exemplo (tirado de `docs/exemplos.md`, não executado por nós)

Request:

```json
{
  "id": "6194602ea71cbf9431c236de4409d920",
  "versao": "1.0.0",
  "dhFatoGerador": "2027-03-10T10:00:00-03:00",
  "municipio": 4314902,
  "uf": "RS",
  "itens": [
    {
      "numero": 3, "nbs": "122011200", "cst": "200", "cClassTrib": "200028",
      "baseCalculo": 1200.00,
      "aliquotasNominais": { "cbs": 8.8, "ibsEstadual": 0.05, "ibsMunicipal": 0.05 }
    }
  ]
}
```

Resposta (trecho do item):

```json
{ "nObj": 3, "estadoItem": "CALCULO_SIMULADO",
  "tribCalc": { "IBSCBS": { "CST": "200", "cClassTrib": "200028", "gIBSCBS": {
    "vBC": "1200.00",
    "gIBSUF":  { "pIBSUF": "0.05", "gRed": { "pRedAliq": "60.00", "pAliqEfet": "0.02" }, "vIBSUF": "0.24" },
    "gIBSMun": { "pIBSMun": "0.05", "gRed": { "pRedAliq": "60.00", "pAliqEfet": "0.02" }, "vIBSMun": "0.24" },
    "vIBS": "0.48",
    "gCBS":    { "pCBS": "8.80", "gRed": { "pRedAliq": "60.00", "pAliqEfet": "3.52" }, "vCBS": "42.24" } } } } }
```

A resposta traz também `memoriaCalculo` (texto) por grupo e `total.tribCalc` (`IBSCBSTot`, `ISTot`).

**Produto de soldas (a executar quando houver Java 25):** o banco confirma a NCM `83111000` (eletrodos revestidos para soldar a arco, vigência 2022→9999) e `85151100`/`85151900` (máquinas de solda). O `cst`/`cClassTrib` de cada um **não foi definido por nós**: deve ser obtido em `/dados-abertos/classificacoes-tributarias/ncm-aplicavel` ou `/ncm` e validado pelo contador.

## Estados do item e erros

- `estadoItem`: `CALCULADO`, `CALCULO_SIMULADO`, `INCONSISTENCIA_ENTRADA`, `NAO_IMPLEMENTADO`, `FALHA_TECNICA`. Na observabilidade a resposta é 200 mesmo com item em erro: **sempre verificar `estadoItem`**.
- Erros usam `ProblemDetail` (RFC 7807): `title`, `detail`, status.

| HTTP | Quando |
|---|---|
| 400 | JSON inválido, campo fora do formato/validação, parâmetro inválido, estrutura inconsistente |
| 404 | entidade não encontrada (ex.: alíquota de referência de 2027) |
| 422 | regra de negócio violada no `/regime-geral` (ex.: NCM não vinculada) |
| 500 | erro interno |

Códigos de erro comuns (`REG-xxx`): 001 NCM e NBS juntas · 002 NCM não encontrada · 003 NBS não encontrada · 004 CST não encontrado · 005 cClassTrib não encontrada · 006 cClassTrib não vinculada ao CST · 009 tributação regular não informada · 011 NCM não vinculada à cClassTrib · 012 NBS não vinculada · 013/014 Imposto Seletivo faltando/indevido · 015/016 NCM/NBS incompleto · 024 campo inválido. Lista completa: `ProblemType.java` ou `GET /observabilidade/erros?codigo=`.

Erros comuns de uso: omitir `aliquotasNominais` em 2027; enviar `aliquotasNominais` antes de 2027; informar NCM e NBS juntas; `cst` ou `cClassTrib` com tamanho errado; omitir `baseCalculo`; consultar dados abertos sem `data`.

## Implicações para a arquitetura

- **CORS:** `WebSecurityConfig` usa `.cors(withDefaults())`, mas **não existe** `CorsConfigurationSource`/`WebMvcConfigurer` no código. Sem essa configuração o navegador, a partir do GitHub Pages, será bloqueado. Será preciso adicionar a origem permitida (fork) ou usar um proxy.
- **HTTPS:** a API serve HTTP puro na 8080; o GitHub Pages é HTTPS (mixed content), então a hospedagem precisa de TLS (proxy reverso/plataforma).
- **Sem autenticação:** a API fica aberta; convém restringi-la por origem/rede ou colocá-la atrás de um proxy.
