# 0005. Venda no balcão e caixa diário

Status: aceita (Fase 3)

## Contexto

No balcão, o funcionário passa produtos (leitor de código de barras ou busca), opcionalmente identifica o
cliente pelo CPF, dá desconto, recebe em dinheiro, Pix, débito ou crédito parcelado e dá troco. A venda
tira do estoque (livro-razão da decisão 0004). O dinheiro físico passa por um caixa que abre de manhã,
pode ter sangria (retirada) e suprimento (reforço de troco) e fecha à noite com a contagem. O dono quer
ver quanto as maquininhas cobraram (taxa por parcela); o funcionário não vê.

## Decisão

**A venda é um registro imutável.** `venda` e `venda_item` guardam o retrato do momento: preço unitário,
subtotal, desconto, total, forma de pagamento, troco e a taxa do cartão daquele dia. Se o preço do produto
mudar amanhã, a venda de hoje não muda. Um trigger recusa `UPDATE` e `DELETE` (mesma função genérica
`registro_imutavel()` usada no lançamento de caixa). Cancelamento vira estorno numa fase futura.

**A venda tira do estoque como `VENDA` no livro-razão.** Nova migração (V4) acrescenta o tipo `VENDA`
e a coluna `venda_id` em `movimentacao_estoque`, com `CHECK` de que toda movimentação de venda aponta
para uma venda. A baixa segue FEFO, mas **só com lotes dentro da validade**: produto vencido não se vende.

**Ordem fixa das travas, para não dar deadlock.** Uma venda trava primeiro o caixa aberto e depois os
produtos, sempre em ordem crescente de id. Duas vendas com os mesmos produtos em ordens diferentes
(A depois B, B depois A) poderiam esperar uma pela outra para sempre; com a ordem fixa, uma sempre espera
a outra terminar. Travar o caixa também impede vender num caixa que está sendo fechado.

**Dinheiro em `NUMERIC(12,2)` e `BigDecimal`, arredondamento HALF_UP.** As contas ficam numa classe
pura (`CalculoVenda`), sem banco nem Spring, testada sozinha:
- subtotal = soma dos itens (granel: preço/kg × gramas ÷ 1000);
- desconto em R$ ou em % do subtotal; não pode zerar a venda;
- total = subtotal − desconto (o banco confere com `CHECK`);
- troco = recebido − total, só no dinheiro;
- taxa = total × percentual da maquininha (débito ou crédito em N parcelas).

**Desconto acima de 10% só com o dono.** Funcionário pode dar até 10% do subtotal; o dono, sem limite.

**Produto que exige receita** só passa se o vendedor marcar que conferiu a receita (`receita_conferida`
fica gravado no item). Na fase 5 a receita da veterinária aparece no balcão e substitui a marcação manual.

**Um caixa aberto por vez, e ele é do dia.** Um índice único parcial (`WHERE status = 'ABERTO'`) garante
no banco que não existem dois caixas abertos. Venda, sangria e suprimento exigem caixa aberto **hoje**;
se o de ontem ficou aberto, é preciso fechá-lo primeiro.

**Fechamento com conferência.** Dinheiro esperado = abertura + vendas em dinheiro + suprimentos − sangrias.
O funcionário informa quanto contou; diferença = contado − esperado. Diferença diferente de zero exige
justificativa. Depois de fechado, o caixa não muda.

**Permissões.** Vender e operar o caixa: dono e funcionário. Veterinária e cliente: 403. Taxas de cartão:
só o dono vê e edita; nas respostas de venda e caixa, taxa e valor líquido vêm `null` para quem não é dono.

## Consequências

- Duas vendas simultâneas do último item: uma passa, a outra recebe 422 "estoque insuficiente".
- Vendas da loja inteira passam em fila pelo caixa. Para uma loja de bairro, é imperceptível.

## Gaps para decidir depois

- Cancelamento/estorno de venda e troca de produto.
- Pagamento dividido em duas formas (parte no dinheiro, parte no cartão).
- Nota fiscal fica fora do escopo (decisão do protótipo).
