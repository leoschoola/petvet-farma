# 0004. Catálogo e estoque como livro-razão, com lotes e FEFO

Status: aceita (Fase 2)

## Contexto

A loja vende ração por unidade e a granel (por quilo), petiscos, acessórios e remédios. Remédio tem lote
e validade, alguns exigem receita. O dono precisa saber quanto tem, de onde veio cada número e o que está
para vencer. Nas fases 3 e 4, balcão e loja online vão tirar do mesmo estoque, às vezes ao mesmo tempo.

## Decisão

**Estoque é um livro-razão.** Cada mudança vira uma linha em `movimentacao_estoque` (entrada, ajuste,
perda; venda entra na fase 3), com quem fez, quando e por quê. A linha nunca é alterada nem apagada:
um trigger no PostgreSQL recusa `UPDATE` e `DELETE`. Errou? Lança outra movimentação que corrige.
É como um extrato de banco: o saldo é consequência das linhas, e dá para auditar cada centavo.

**Lote guarda o saldo por validade.** Toda entrada cai num lote (quando o produto não controla validade,
num lote "sem lote"). `lote.quantidade_atual` é uma projeção do livro-razão, atualizada na mesma transação,
com `CHECK (quantidade_atual >= 0)`. O saldo do produto é a soma dos lotes. Um teste confere que soma dos
lotes = soma das movimentações.

**FEFO (first expired, first out).** Baixa sem lote informado consome primeiro o lote que vence antes
(`ORDER BY validade NULLS LAST, id`). Remédio perto do vencimento sai antes.

**Trava pessimista na baixa.** Antes de tirar estoque, o service trava a linha do produto
(`SELECT ... FOR UPDATE`). Duas baixas ao mesmo tempo esperam uma pela outra, e a segunda vê o saldo
já reduzido. Sem a trava, as duas leriam saldo 5, tirariam 4 cada uma e o estoque ficaria negativo
(o CHECK pegaria, mas como erro 500). A fase 4 (reserva online) reaproveita isso.

**Quantidade em número inteiro na unidade base.** Produto por unidade: unidades. Granel: gramas.
A API nunca recebe "1,5 kg": recebe 1500. Dinheiro é `NUMERIC(12,2)` no banco e `BigDecimal` no Java,
nunca `double` (0,1 + 0,2 ≠ 0,3 em ponto flutuante). Preço do granel é por quilo e o valor de uma
pesagem é arredondado para centavos com `HALF_UP` (regra do caixa).

**Código de barras validado.** GTIN-8, 12, 13 ou 14 com dígito verificador (como o CPF), único por produto.

**Foto do produto no banco.** Até 1 MB, só JPEG, PNG ou WebP, conferidos pelos primeiros bytes do arquivo
(não pelo nome nem pelo Content-Type, que o cliente escolhe). Servida com `nosniff` e cache.
Num projeto maior, iria para um storage de objetos (S3); aqui cabe no Postgres e simplifica o deploy.

**Quem faz o quê.** Catálogo público (`GET /produtos`, `/categorias`): só o que está ativo, sem custo e
sem quantidade exata. Estoque (consulta): dono, funcionário e veterinária. Cadastro de produto, entrada
e baixa: dono e funcionário. Custo de compra: só o dono vê.

## Consequências

- Saldo nunca é editado direto; inventário (contagem) vira ajuste com motivo.
- Toda baixa trava o produto: simples e correto para uma loja; com muito volume, viraria fila.
- Gaps: buscar foto pelo código de barras numa base externa (Open Pet Food Facts) e alerta por WhatsApp
  de validade ficam para depois; custo médio e margem entram no painel do dono (fase 6).
