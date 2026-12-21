# 0006 — Loja online, reserva com sinal e entrega

- **Status:** aceita (Fase 4)
- **Harness:** alto (dinheiro, estoque, permissão, schema, integração externa simulada)

## Contexto

O cliente quer comprar pelo celular: receber em casa (até 3 km, frete R$ 5) ou reservar e retirar na
loja pagando 20% de sinal. Se não retirar no dia escolhido, o sinal vira crédito. A equipe acompanha
os pedidos e o cliente vê o andamento como no iFood.

## Decisões

1. **Um `Pedido` para os dois casos**, com `tipo` ENTREGA ou RETIRADA. A diferença está em poucas
   colunas (endereço × sinal e dia), e CHECKs no banco garantem a coerência
   (`(tipo='ENTREGA') = (endereco_entrega IS NOT NULL)` etc.).
2. **Máquina de estados no enum `StatusPedido`.** Cada status sabe para onde pode ir; `Pedido.mudarStatus`
   recusa saltos com 422. Cada mudança grava um `PedidoEvento` imutável: é a linha do tempo.
3. **Estoque sai na hora do pedido** (movimentação `PEDIDO`, FEFO só com lotes válidos), inclusive na
   reserva. Cancelamento e expiração devolvem aos **mesmos lotes** (`DEVOLUCAO_PEDIDO`). O livro-razão
   continua explicando qualquer saldo.
4. **Preço sempre do servidor.** O front manda só produto e quantidade; o item guarda o retrato do preço.
5. **Crédito na loja é um livro-razão** (`credito_cliente`, imutável). Saldo = soma. Para dois pedidos
   simultâneos não gastarem o mesmo saldo, o cliente é travado (`FOR UPDATE`) antes de ler o saldo.
6. **Ordem fixa de travas:** cliente → produtos (pedido novo); caixa → pedido (retirada);
   pedido → produtos (cancelar/expirar). Produtos sempre por último e por id: sem ciclo, sem deadlock.
7. **Portas para o mundo externo:** `GatewayPagamento`, `Notificador` e `AreaEntrega` são interfaces.
   As implementações de hoje são simples (gateway fake, aviso no app, tabela de CEPs); trocar por
   Mercado Pago, WhatsApp ou cálculo de distância real é uma classe nova, sem tocar no service.
8. **Cobrança por último e compensação.** O gateway só é chamado depois de todas as validações. Se algo
   falhar depois da cobrança, o service estorna (compensação) e a transação desfaz o resto. O `flush`
   fica dentro do `try` para que erros do banco apareçam ali, e não depois do `return`.
9. **Nenhum dado de cartão passa pela API.** O pagamento é simulado; `simularRecusa` existe só para a
   demo e os testes mostrarem o caminho da recusa.
10. **Área de entrega por prefixo de CEP** (tabela `area_entrega`), sem geocodificação externa na v1.
11. **Retirada paga o restante no caixa do dia.** Entra no resumo por forma e no dinheiro esperado,
    com taxa de cartão (só o dono vê), reaproveitando o `CalculoVenda`.
12. **Job diário** (`@Scheduled`, 00:05) expira reservas vencidas, uma por transação. Desligado nos
    testes (`app.jobs.ativos=false`), que chamam o service direto.
13. **Produto com receita não é vendido online** (só no balcão, com a receita conferida).

14. **Estorno só depois do commit** (`TransactionSynchronization.afterCommit`). Estornar no meio da
    transação e depois dar rollback deixaria o pedido "recebido" com o dinheiro devolvido, e um segundo
    cancelamento estornaria de novo. Se o estorno falhar depois do commit, o log aponta pedido e cobrança
    para acerto manual (gateway real: fila com nova tentativa).
15. **Reserva só segura lote que vale até o dia da retirada**, não só hoje: senão o FEFO pegaria o lote
    que vence antes e o cliente receberia produto vencido.
16. **Sinal mínimo de R$ 0,01.** 20% de um total de até R$ 0,02 arredonda para zero; sem sinal não há o
    que virar crédito, então a reserva é recusada.
17. **No cancelamento, trava os produtos antes de ler os lotes.** Lido antes da trava, o saldo do lote
    podia estar velho (venda no balcão no meio) e a devolução gravaria por cima.

## Consequências e gaps

- Chamar um serviço externo dentro de uma transação segura travas enquanto ele responde. Com o fake é
  instantâneo; com um gateway real, o caminho é cobrança em duas etapas (pendente → webhook).
- A lista de CEPs é aproximada; o dono vai poder editá-la no painel (Fase 6).
- Crédito só é usado na loja online por enquanto; no balcão entra junto com o estorno de venda.
- Avisos ficam no app; o envio por WhatsApp (outbox) é da Fase 6.
