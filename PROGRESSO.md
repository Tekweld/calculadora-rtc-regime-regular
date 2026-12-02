# PROGRESSO — boxer-precificacao-2027

Última atualização: 02/12/2026

## Feito

- [x] **Etapa 0:** API da Receita executada com Java 25 (v1.7.3, banco V0074); cálculo de teste com NCM 83111000 ok; contrato em `docs/API-RECEITA.md`.
- [x] **Etapa 1 (definição):** respostas do usuário registradas abaixo; `CLAUDE.md` criado.
- [x] Arquitetura em `docs/ARQUITETURA.md`; decisão: API no Cloud Run, frontend na Vercel.
- [x] Preparação para o Cloud Run: porta via `PORT`, CORS por `CORS_ORIGENS` (testado), `Dockerfile` (não testado: sem Docker aqui).

## Definições do usuário (Etapa 1)

| Tema | Resposta |
|---|---|
| Problema | Simular o preço de venda 2027 |
| Usuários | Financeiro / Diretoria |
| MVP | Cadastro de produtos · cálculo de preço 2027 · parâmetros de alíquotas · comparativo hoje vs 2027 |
| Dados do produto | NCM, descrição, unidade, custo, markup, UF origem/destino, CST, cClassTrib |
| Fórmula | **Markup sobre o custo** |
| Tributos atuais | ICMS, PIS, COFINS; regime **Lucro Real** |
| Créditos | Custo já é **líquido de créditos** |
| Preço | **CBS/IBS embutidos** no preço cheio (sem destaque por fora) |
| Comparativo | **Mantém a margem (markup); o preço muda** |
| Alíquotas | Bruno edita CBS e IBS na tabela de parâmetros |

## Fórmula de preço — PROPOSTA (não implementar antes de confirmar)

Com markup sobre o custo e tributos embutidos ("por dentro"), a forma usual é:

```
preço = custo × (1 + markup) / (1 − soma das alíquotas embutidas no preço)
```
- **Hoje:** alíquotas embutidas = ICMS + PIS + COFINS (valores vêm da tabela de parâmetros, não do código).
- **2027:** alíquotas embutidas = ICMS + CBS + IBS (CBS/IBS vindos de `aliquotasNominais`, com a base/validação da API da Receita).
- Comparativo: mesmo markup nos dois cenários; diferença = preço 2027 − preço hoje.

⚠️ É uma proposta do assistente, **não** uma regra confirmada. Ver pendências.

## Pendências tributárias / de regra (precisam do usuário ou do contador)

1. **Confirmar a fórmula acima** com o contador (markup "por dentro" com divisor, ou outra variante).
2. **Interação entre ICMS e CBS/IBS na base de cálculo em 2027** (o que entra na base de quê durante a transição). Não assumido; confirmar com o contador antes de implementar o gross-up.
3. **Custo 2027 ≠ custo hoje?** O custo é líquido de créditos; em 2027 o crédito de compras passa a ser CBS/IBS (e não PIS/Cofins), então o custo líquido de 2027 pode mudar. Decidir: campo separado "custo 2027" ou o mesmo custo nos dois cenários.
3b. **Alíquotas vigentes hoje** de ICMS (por UF), PIS e COFINS (regime não cumulativo do Lucro Real): valores a cadastrar na tabela de parâmetros pelo admin/contador.
4. **CST/cClassTrib por NCM** das soldas: a API aceitou `000/000001` para 83111000; contador deve validar cada NCM.
5. **CBS 11,2% ou 11,3% em 2027**: aguarda confirmação do Senado (Bruno atualizará a tabela de parâmetros).
6. **Imposto Seletivo / ZFM:** verificar se algum produto da Boxer é afetado.

## Decisões abertas (aguardam o usuário)

- [x] Hospedagem da API: **Google Cloud Run** (conta do usuário já criada). Deploy ainda NÃO feito — aguarda o usuário rodar o comando de `docs/ARQUITETURA.md`.
- [ ] Criar repositório `boxer-precificacao-2027` (frontend, deploy na Vercel) na organização Tekweld.
- [ ] Criar projeto Supabase `boxer-precificacao-2027` (pode haver custo conforme o plano).

## Próximos passos (ordem do padrão Boxer)

1. Definir modelo de dados e criar o banco (tabelas, RLS, `log_alteracoes`) — após as decisões acima.
2. Layout → login → listagem → criação → edição → exclusão lógica → permissões → log.
3. Parâmetros de alíquotas e cálculo (após confirmação da fórmula).
