# Arquitetura e hospedagem — boxer-precificacao-2027

> **Proposta para decisão.** Nada foi implantado nem contratado. Valores de custo são **estimativas aproximadas** (verificar a tabela de preços vigente de cada provedor antes de decidir).

## Visão geral

```
Navegador (GitHub Pages, HTTPS)          Supabase (dedicado)
  HTML + JS puro  ───────────────────►   Auth (e-mail+senha), Postgres + RLS
        │                                 produtos, parametros_aliquotas, log_alteracoes
        │  POST /api/calculadora/regime-geral (HTTPS, CORS)
        ▼
API da Receita (Java 25, Spring Boot, SQLite somente leitura)  ← hospedagem a decidir
```

- O frontend lê produtos e parâmetros do Supabase e monta o request da API (`aliquotasNominais` vêm da tabela de parâmetros, nunca do código).
- A API é **stateless e somente leitura** (SQLite embarcado, gerado pelo Flyway): ótima candidata a container.

## Opções de hospedagem da API

| Opção | Prós | Contras | Custo estimado |
|---|---|---|---|
| **A. Google Cloud Run** (container) | HTTPS e domínio automáticos; escala a zero; sem manutenção de servidor; `gcloud` já disponível aqui | Partida a frio da JVM (~10-20 s) se `min-instances=0`; exige conta GCP com faturamento | ~US$0-5/mês com escala a zero (uso interno baixo); ~US$15-30/mês com 1 instância sempre ativa |
| **B. Render / Railway / Fly.io** (container) | Deploy direto do GitHub; HTTPS automático; simples | Plano gratuito dorme ou é limitado; instância sempre ativa custa mensalidade fixa | ~US$7-25/mês |
| **C. VPS** (Hetzner, DigitalOcean, Locaweb…) | Preço fixo baixo; controle total; sem partida a frio | Você mantém SO, Java, TLS (Caddy/nginx + Let's Encrypt), atualizações | ~US$5-12/mês |
| **D. Servidor/PC interno da Boxer** | Custo zero | HTTPS público e disponibilidade ficam por conta da Boxer; o GitHub Pages (HTTPS) não chama HTTP (mixed content) | ~R$0 + infra |

**Recomendação:** **A (Cloud Run)** para começar — custo mínimo, HTTPS pronto e zero manutenção; se a partida a frio incomodar, usar `min-instances=1` (ou migrar para B/C). Decisão final é sua.

## O que precisa mudar para o frontend chamar a API

1. **Imagem Docker** (a criar): base JDK 25, copia `target/api-regime-geral.jar` e o `calculadora/db/calculadora-pro.db` gerado pelo Flyway no build; `java -Dspring.profiles.active=offline -jar …`. Porta via variável `PORT` (a API usa 8080 fixa em `application-offline.yml`; ajustar para `${PORT:8080}`).
2. **CORS** (mudança necessária no Java): hoje `.cors(withDefaults())` sem nenhuma origem configurada → o navegador bloqueia a chamada vinda do GitHub Pages. Adicionar um `CorsConfigurationSource` lendo a origem permitida de variável de ambiente (ex.: `CORS_ORIGENS=https://tekweld.github.io`), sem origens fixas no código.
3. **HTTPS:** fornecido pela plataforma (A/B) ou por proxy reverso (C). Obrigatório, pois o GitHub Pages é HTTPS.
4. **URL configurável no frontend:** constante única `API_URL` no topo do JS (a URL não é segredo). Trocar de provedor = trocar uma linha.
5. **Segurança da API:** hoje é aberta (`permitAll`, sem autenticação). Para o MVP, CORS restrito + URL não divulgada é um controle fraco (CORS não impede chamadas fora do navegador). Endurecimento opcional: colocar uma **Supabase Edge Function** como proxy que valida o JWT do usuário logado antes de repassar à API, e deixar a API privada.
6. **Dados enviados à API:** apenas a base de cálculo, NCM, CST/cClassTrib, UF/município e alíquotas — o custo interno e o markup **não** precisam sair do navegador/Supabase.
7. **Atualização do banco da Receita:** o banco evolui com as migrações do upstream (fork). Definir rotina para sincronizar o fork e reconstruir a imagem.

## Próximos passos (aguardam sua confirmação)

- Escolher a opção de hospedagem.
- Criar o repositório `boxer-precificacao-2027` (frontend) e o projeto Supabase dedicado.
- Só então: Dockerfile + ajuste de CORS neste fork e primeiro deploy (com sua aprovação explícita para qualquer recurso pago).

---

## Decisão: Google Cloud Run (conta já criada pelo usuário)

Frontend na Vercel (padrão Boxer: GitHub + Vercel + Supabase) → API da Receita em container no Cloud Run.

### Já preparado neste repositório (testado localmente, sem Docker)

- `server.port: ${PORT:8080}` — o Cloud Run define `PORT`.
- `CorsConfig` — origens permitidas via variável `CORS_ORIGENS` (separadas por vírgula; vazio = nenhuma). Testado: origem permitida recebe `Access-Control-Allow-Origin`; outra origem recebe 403 no preflight.
- `Dockerfile` (2 estágios: Flyway gera o banco + Maven empacota; imagem final JRE 25, usuário sem privilégios) e `.dockerignore`.
- ⚠️ **O `Dockerfile` ainda não foi testado**: o ambiente de desenvolvimento não tem daemon Docker. O primeiro build real será no Cloud Build; pode exigir ajuste.

### Deploy (executado pelo usuário, no Cloud Shell ou na máquina com `gcloud` logado — NÃO executado pelo assistente)

Pré-requisitos: projeto GCP com faturamento ativo; APIs Cloud Run, Cloud Build e Artifact Registry habilitadas (o `gcloud` oferece habilitar no primeiro deploy).

```bash
gcloud run deploy boxer-api-receita \
  --source . \
  --region southamerica-east1 \
  --memory 1Gi --cpu 1 --cpu-boost \
  --min-instances 0 --max-instances 2 \
  --allow-unauthenticated \
  --set-env-vars CORS_ORIGENS=https://SEU-APP.vercel.app
```

- `--min-instances 0`: custo ~zero quando ocioso; a 1ª chamada após inatividade leva alguns segundos (partida da JVM). Trocar para `1` elimina a espera, com custo mensal fixo maior.
- `--allow-unauthenticated`: necessário para o navegador chamar a API diretamente. Como a API é aberta, o endurecimento futuro é um proxy autenticado (função Vercel ou Supabase Edge Function validando o JWT) com a API privada.
- Memória: 1 GiB é o ponto de partida; subir para 2 GiB se houver falta de memória.
- `CORS_ORIGENS`: usar o domínio real da Vercel (e o domínio próprio, se houver). Para testar localmente, incluir `http://localhost:PORTA`.
- Após o deploy, a URL (`https://boxer-api-receita-xxxx.southamerica-east1.run.app`) vira a constante `API_URL` do frontend.

### Validação pós-deploy

1. `GET {URL}/api/calculadora/dados-abertos/versao` → versão da API/banco.
2. `POST {URL}/api/calculadora/regime-geral` com o produto de teste (NCM 83111000, base 1000) → CBS 112,00 / IBS 1,00 com as alíquotas de teste.
3. Chamada de uma origem não listada deve falhar no navegador (CORS).

### Atualização futura

Sincronizar o fork com o upstream da Receita e reexecutar o deploy (o Dockerfile regera o banco a cada build).
