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
