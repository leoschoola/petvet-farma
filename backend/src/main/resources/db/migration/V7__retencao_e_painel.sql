-- Fase 6: mensagens de WhatsApp (outbox), clientes sumidos e painel do dono (decisão 0008).

-- Outbox: quem quer avisar o cliente só grava uma linha aqui, na mesma transação da regra de negócio.
-- Outro processo lê a fila e fala com o WhatsApp. Se ele cair, a mensagem continua na fila.
CREATE TABLE mensagem (
    id                   BIGSERIAL    PRIMARY KEY,
    cliente_id           BIGINT       NOT NULL REFERENCES cliente (id),
    tipo                 VARCHAR(10)  NOT NULL,
    -- Identidade do aviso (ex.: "vacina:42"). O mesmo aviso não entra duas vezes, nem com dois servidores.
    chave                VARCHAR(80)  NOT NULL,
    texto                VARCHAR(600) NOT NULL,
    status               VARCHAR(10)  NOT NULL DEFAULT 'PENDENTE',
    tentativas           SMALLINT     NOT NULL DEFAULT 0,
    -- PENDENTE: quando tentar. ENVIANDO: até quando esperar a resposta antes de considerar perdida.
    proxima_tentativa_em TIMESTAMP    NOT NULL,
    -- "Saiu para entrega" não serve no dia seguinte: depois disso a mensagem é cancelada.
    expira_em            TIMESTAMP    NOT NULL,
    motivo               VARCHAR(120),
    criado_em            TIMESTAMP    NOT NULL,
    enviada_em           TIMESTAMP,
    CONSTRAINT mensagem_chave_unica UNIQUE (chave),
    CONSTRAINT mensagem_tipo CHECK (tipo IN ('PEDIDO', 'RESERVA', 'VACINA', 'SUMIDO')),
    CONSTRAINT mensagem_status CHECK (status IN ('PENDENTE', 'ENVIANDO', 'ENVIADA', 'FALHOU', 'CANCELADA')),
    CONSTRAINT mensagem_enviada_com_data CHECK ((status = 'ENVIADA') = (enviada_em IS NOT NULL)),
    CONSTRAINT mensagem_motivo CHECK (status NOT IN ('FALHOU', 'CANCELADA') OR motivo IS NOT NULL)
);

-- A fila só interessa enquanto não terminou: índice parcial, pequeno mesmo com milhares de enviadas.
CREATE INDEX mensagem_fila_idx ON mensagem (proxima_tentativa_em, id) WHERE status IN ('PENDENTE', 'ENVIANDO');
CREATE INDEX mensagem_criado_idx ON mensagem (criado_em DESC, id DESC);

-- Visita = o que prova que o cliente apareceu: comprou no balcão, pediu online ou trouxe o pet.
CREATE VIEW visita_cliente AS
    SELECT cliente_id, criado_em AS quando FROM venda WHERE cliente_id IS NOT NULL
    UNION ALL
    SELECT cliente_id, COALESCE(retirada_em, criado_em) FROM pedido WHERE status NOT IN ('CANCELADO', 'EXPIRADO')
    UNION ALL
    SELECT p.cliente_id, a.iniciado_em FROM atendimento a JOIN pet p ON p.id = a.pet_id;

-- Faturamento em um lugar só. Reserva conta quando é retirada (antes disso há só o sinal, que pode virar crédito).
CREATE VIEW faturamento AS
    SELECT 'BALCAO' AS origem, criado_em AS quando, total, taxa_valor AS taxa FROM venda
    UNION ALL
    SELECT 'ENTREGA', criado_em, total, 0 FROM pedido WHERE tipo = 'ENTREGA' AND status <> 'CANCELADO'
    UNION ALL
    SELECT 'RETIRADA', retirada_em, total, COALESCE(retirada_taxa_valor, 0) FROM pedido WHERE status = 'RETIRADO';

-- O mesmo, por produto. O desconto da venda é dividido entre os itens na proporção do valor de cada um.
CREATE VIEW faturamento_item AS
    SELECT i.produto_id, v.criado_em AS quando, i.quantidade, i.total * v.total / v.subtotal AS total
    FROM venda_item i JOIN venda v ON v.id = i.venda_id
    UNION ALL
    SELECT i.produto_id, COALESCE(p.retirada_em, p.criado_em), i.quantidade, i.total
    FROM pedido_item i JOIN pedido p ON p.id = i.pedido_id
    WHERE (p.tipo = 'ENTREGA' AND p.status <> 'CANCELADO') OR p.status = 'RETIRADO';

CREATE INDEX venda_criado_idx ON venda (criado_em);
CREATE INDEX pedido_criado_idx ON pedido (criado_em);
