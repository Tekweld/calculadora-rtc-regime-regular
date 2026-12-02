# CLAUDE.md — boxer-precificacao-2027 (Boxer Soldas / Tekweld)

Sistema interno para simular o preço de venda de 2027 sob a Reforma Tributária do Consumo (LC 214/2025), usando como motor de cálculo a API oficial da Receita (este repositório, fork de `ReceitaFederal/calculadora-rtc-regime-regular`).

## Regras de ouro

1. **Nunca fixar no código** alíquota, CST, cClassTrib ou base de cálculo. Tudo vem da API da Receita ou da tabela de parâmetros do sistema (editável pelo admin, com vigência).
2. **Dúvida tributária → sinalizar, não assumir.** Registrar em `PROGRESSO.md` (seção "Pendências tributárias") e perguntar ao usuário/contador.
3. **A fórmula de preço não é inventada**: só entra no código depois de confirmada pelo usuário/contador (ver `PROGRESSO.md`).
4. **Não fazer deploy nem criar recursos pagos** (Supabase, hospedagem) sem confirmação explícita do usuário.
5. Uma funcionalidade por vez; testar antes de avançar; commit em português a cada etapa concluída.

## Repositórios

- **Este repo (`calculadora-rtc-regime-regular`, fork Tekweld):** motor de cálculo Java (API da Receita) + documentação (`docs/API-RECEITA.md`, `docs/ARQUITETURA.md`). Alterações no código Java devem ser mínimas e justificadas (ex.: CORS).
- **Frontend: repositório próprio `boxer-precificacao-2027`** na organização Tekweld (padrão Boxer: um sistema por repo), projeto na Vercel ligado ao repo (deploy da `main`). *A criar, com confirmação do usuário.*

## Padrão obrigatório Boxer

**Frontend:** HTML + JavaScript puro, CSS inline no próprio HTML, sem frameworks (React/Vue/Angular proibidos sem autorização da liderança).

**Backend/banco:** Supabase dedicado chamado `boxer-precificacao-2027`.
- Tabelas e colunas em `snake_case`, em português.
- Colunas `criado_em` (timestamp) e `ativo` (boolean) nas tabelas principais.
- RLS ativado em **todas** as tabelas; policies validam perfil.
- Tabela `log_alteracoes` (`usuario_id`, `usuario_email`, `tabela_ref`, `registro_id`, `campo`, `valor_anterior`, `valor_novo`, `criado_em`).
- Apenas a **anon key** no frontend. Nunca a `service_role`.
- Exclusão sempre **lógica** (`ativo = false`).

**Autenticação:** Supabase Auth (e-mail + senha); perfis `admin` e `editor`; sessão que expira. Usuários criados pelo admin no painel Supabase com "Auto Confirm User". Rotas/ações de admin verificam o perfil no frontend **e** nas policies.

**Segurança:** nada de `localStorage`/`sessionStorage` para dados sensíveis; nenhuma credencial/token/senha no código ou nos commits.

**Hospedagem do frontend:** Vercel, com deploy automático a partir do GitHub (branch `main`). *Novo padrão Boxer: GitHub (código) + Vercel (frontend) + Supabase (banco/auth). Substitui o GitHub Pages dos padrões antigos.*

**Visual:**
```css
font-family: 'Outfit', sans-serif;  /* Google Fonts, pesos 300-700 */
--boxer-azul-escuro: #1d327b;  /* primária */
--boxer-azul-medio:  #162666;  /* hover */
--boxer-azul-claro:  #25bbee;  /* destaques */
--boxer-vermelho:    #e30613;  /* alertas/exclusão */
--boxer-bg:          #f0f4f8;
--boxer-border:      #d0d8e8;
```
Topbar: `linear-gradient(135deg, #1d327b, #162666)` com `border-bottom: 3px solid #25bbee`. Botão primário `#1d327b`; botão de exclusão branco com texto `#e30613`; cards brancos com borda `#d0d8e8` e raio 8px; inputs com foco `#25bbee`.

**Nomenclatura:** arquivos HTML em kebab-case (`painel-admin.html`); variáveis e funções JS em camelCase (verbo nas funções: `loadProdutos()`); IDs HTML em camelCase; commits em português descritivos.

## Ordem de desenvolvimento

layout → login → listagem → criação → edição → exclusão lógica (`ativo=false`) → permissões → log de alterações.
Banco primeiro: criar tabelas, ativar RLS, policies e testar manualmente antes de escrever o frontend.

## Escopo do MVP (definido pelo usuário)

- Usuários: Financeiro / Diretoria.
- Cadastro de produtos: NCM, descrição, unidade, custo, markup, UF origem/destino, CST, cClassTrib.
- Parâmetros de alíquotas (CBS, IBS e demais) com vigência — editados pelo **admin (Bruno)**.
- Cálculo do preço de venda 2027 (chama a API da Receita).
- Comparativo "hoje vs 2027" **mantendo a margem (markup) e variando o preço**.
- Preço de venda "cheio": CBS/IBS **embutidos**, sem destaque por fora.

## Contexto de negócio

- Empresa no **Lucro Real**; tributos atuais: ICMS, PIS, COFINS.
- Formação de preço: **markup sobre o custo**.
- O custo informado é **líquido de créditos**.
- Referência 2027 (apenas validação, nunca no código): CBS substitui PIS/Cofins (alíquota de referência TCU 11,3%, redução de 0,1 p.p. em 2027-2028, sujeita ao Senado); IBS em teste 0,1% (0,05% UF + 0,05% município); IPI zerado (exceto ZFM); Imposto Seletivo começa; ICMS integral.

## Como rodar a API da Receita (Java 25 obrigatório)

```bash
mkdir -p ./calculadora/db
./mvnw flyway:migrate -Dflyway.configFiles=./flyway/flyway-pro.conf --batch-mode --errors
export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 PATH=$JAVA_HOME/bin:$PATH
./mvnw -DskipTests package
java -Dspring.profiles.active=offline -jar target/api-regime-geral.jar   # http://localhost:8080/api
```
Contrato resumido: `docs/API-RECEITA.md`. Em 2027 a API **exige** `aliquotasNominais` no request (não fornece CBS/IBS de 2027) e devolve `calculoSimulado: true`.
