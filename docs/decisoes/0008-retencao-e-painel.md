# 0008 — Retenção de clientes e painel do dono

- **Status:** aceita (Fase 6)
- **Harness:** alto (dinheiro, schema, dados pessoais, integração externa simulada)

## Contexto

O dono quer que o cliente volte: lembrar a vacina que vai vencer e chamar quem parou de vir, pelo WhatsApp
da loja. E quer abrir o sistema e ver como o negócio está: vendas, caixa, margem e o que precisa repor.

## Decisões

1. **Outbox (tabela `mensagem`).** Quem quer avisar o cliente só grava uma linha, na mesma transação da regra
   (`Propagation.MANDATORY`: sem transação aberta, dá erro). Um job lê a fila a cada 30 s e fala com o WhatsApp.
   Pedido desfeito não avisa ninguém; WhatsApp fora do ar não perde aviso nem trava pedido.
2. **Chave única por aviso** (`vacina:42`, `sumido:3:2026-11-08:30`, `pedido:7:ENTREGUE`), gravada com
   `INSERT ... ON CONFLICT DO NOTHING`. O job pode rodar todo dia, ou em dois servidores: o aviso entra uma vez.
   Aviso que foi cancelado, ou falhou e venceu, nunca chegou: esse pode voltar para a fila.
3. **Três passos no envio, uma mensagem por vez:** reservar (transação curta, `FOR UPDATE SKIP LOCKED`) → chamar o WhatsApp **sem
   transação** → gravar o resultado (outra transação). A chamada externa pode demorar e não segura conexão nem trava.
4. **Entrega "pelo menos uma vez".** Se o processo cair entre enviar e gravar, a reserva vence em 5 minutos e a
   mensagem sai de novo. É a escolha consciente: repetir um lembrete é melhor que perdê-lo. A chave vai junto
   para um provedor que saiba descartar repetidas. Resposta atrasada de uma reserva vencida é ignorada.
5. **Falha passageira tenta de novo** com espera crescente (1, 5, 20 e 60 min, 5 tentativas). Número inválido falha na
   hora. O dono vê o motivo e pode reenviar enquanto a mensagem estiver no prazo.
6. **Toda mensagem tem prazo** (pedido 2 h, lembretes 2 dias). "Saiu para entrega" no dia seguinte atrapalha.
   Lembrete e convite só saem no horário da loja; andamento de pedido sai a qualquer hora.
   O aviso de reserva expirada nasce de madrugada e também espera a loja abrir. Aviso novo do mesmo pedido cancela o
   anterior que ainda não saiu, para não chegar fora de ordem.
7. **LGPD:** só recebe quem consentiu. O consentimento é conferido ao entrar na fila **e na hora de enviar**.
   Todo convite diz como sair. Telefone e texto não vão para o log.
8. **"Visita"** (view `visita_cliente`) = compra no balcão com cliente identificado, pedido online válido ou atendimento
   do pet. Venda sem cliente não conta para ninguém. Quem nunca veio não é "sumido".
9. **O robô só chama quem acabou de cruzar** 30, 60 ou 90 dias (até 7 dias depois do corte). Na estreia, a loja não
   dispara mensagem para a base inteira. Para os demais, o dono decide na tela.
10. **Pet que morreu (eutanásia assinada) ou foi desativado não gera mensagem**, e o tutor que só tinha esse pet sai da lista.
11. **Painel sobre views** (`faturamento`, `faturamento_item`): a definição do que conta fica num lugar só.
    Venda do balcão e pedido de entrega contam no dia em que são feitos (com o frete); reserva, só quando é retirada.
    Leitura com `JdbcClient`, sem entidades: o banco soma, o Java não carrega cada venda.
12. **Margem de produtos é estimada** pelo custo médio ponderado das entradas até o fim do período. Produto sem
    custo informado fica de fora e o painel avisa quantos: tratá-lo como custo zero inventaria lucro.
13. **Área de entrega editável** por `PUT /entrega/area/{prefixo}` (idempotente). Pedidos feitos guardam o próprio
    endereço e não mudam.
14. Painel, retenção e áreas são **só do dono**. O painel mostra números da clínica (exames), nunca conteúdo clínico.

## Alternativas descartadas

- **Chamar o WhatsApp dentro da transação do pedido:** serviço lento prende o banco; se o pedido falha depois, o
  cliente já foi avisado.
- **RabbitMQ ou Kafka:** um serviço a mais para operar, e ainda precisaria do outbox para não perder mensagem.
  Uma tabela dá conta do volume de uma loja.
- **Tabela de totais por dia:** mais rápida, mas pode divergir das vendas. Com o volume de uma loja, a view basta.

## Limites conhecidos

- O WhatsApp é simulado. A Cloud API oficial entra como outra implementação de `MensageiroWhatsApp`; ela exige
  modelos de mensagem aprovados pela Meta para falar com quem não escreveu nas últimas 24 h.
- A taxa do pagamento online não entra nas taxas do painel, porque o gateway é simulado.
- O horário da loja está fixo no código (seg a sáb, 9h às 19h); feriado não é considerado.
