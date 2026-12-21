-- Fase 4: loja online, reserva com sinal, crédito na loja, entrega em 3 km e notificações (decisão 0006).

-- Área de entrega: os começos de CEP (5 dígitos) a até ~3 km da loja. Sem geocodificação externa na v1:
-- quem decide é esta tabela, atrás da interface AreaEntrega no código.
CREATE TABLE area_entrega (
    cep_prefixo CHAR(5)     PRIMARY KEY,
    regiao      VARCHAR(80) NOT NULL,
    CONSTRAINT area_entrega_prefixo CHECK (cep_prefixo ~ '^[0-9]{5}$')
);

INSERT INTO area_entrega (cep_prefixo, regiao) VALUES
    ('05810', 'Jardim São Luís'), ('05811', 'Jardim São Luís'), ('05812', 'Jardim São Luís'),
    ('05813', 'Jardim Ângela (divisa)'), ('05814', 'Jardim São João'), ('05815', 'Jardim São João'),
    ('05816', 'Jardim São João'), ('05817', 'Parque Santo Antônio'), ('05818', 'Parque Santo Antônio'),
    ('05819', 'Jardim Monte Azul');

CREATE TABLE pedido (
    id                 BIGSERIAL     PRIMARY KEY,
    cliente_id         BIGINT        NOT NULL REFERENCES cliente (id),
    tipo               VARCHAR(10)   NOT NULL,
    status             VARCHAR(20)   NOT NULL,
    subtotal           NUMERIC(12,2) NOT NULL,
    frete              NUMERIC(12,2) NOT NULL,
    total              NUMERIC(12,2) NOT NULL,
    -- Quanto foi pago na hora do pedido: o total (entrega) ou o sinal de 20% (retirada).
    sinal              NUMERIC(12,2),
    credito_usado      NUMERIC(12,2) NOT NULL,
    pago_online        NUMERIC(12,2) NOT NULL,
    metodo_online      VARCHAR(10),
    cobranca_id        VARCHAR(60),
    data_retirada      DATE,
    -- Retrato do endereço no dia do pedido: mudar o cadastro depois não muda para onde foi.
    endereco_entrega   VARCHAR(300),
    -- Pagamento do restante na retirada, no caixa do dia.
    retirada_caixa_id  BIGINT        REFERENCES caixa (id),
    retirada_por       BIGINT        REFERENCES usuario (id),
    retirada_em        TIMESTAMP,
    retirada_forma     VARCHAR(10),
    retirada_parcelas  SMALLINT,
    retirada_valor     NUMERIC(12,2),
    retirada_recebido  NUMERIC(12,2),
    retirada_troco     NUMERIC(12,2),
    retirada_taxa_percentual NUMERIC(5,2),
    retirada_taxa_valor      NUMERIC(12,2),
    criado_em          TIMESTAMP     NOT NULL,
    atualizado_em      TIMESTAMP     NOT NULL,
    CONSTRAINT pedido_tipo CHECK (tipo IN ('ENTREGA', 'RETIRADA')),
    CONSTRAINT pedido_status_do_tipo CHECK (
        (tipo = 'ENTREGA' AND status IN ('RECEBIDO', 'SEPARANDO', 'SAIU_PARA_ENTREGA', 'ENTREGUE', 'CANCELADO'))
        OR (tipo = 'RETIRADA' AND status IN ('RESERVADO', 'RETIRADO', 'EXPIRADO', 'CANCELADO'))),
    CONSTRAINT pedido_valores CHECK (subtotal > 0 AND frete >= 0 AND total = subtotal + frete
        AND credito_usado >= 0 AND pago_online >= 0),
    CONSTRAINT pedido_entrega CHECK ((tipo = 'ENTREGA') = (endereco_entrega IS NOT NULL)),
    CONSTRAINT pedido_retirada CHECK ((tipo = 'RETIRADA') = (sinal IS NOT NULL AND data_retirada IS NOT NULL)),
    -- O que foi pago agora fecha com o devido: o total na entrega, o sinal na retirada.
    CONSTRAINT pedido_pago_fecha CHECK (credito_usado + pago_online = CASE WHEN tipo = 'ENTREGA' THEN total ELSE sinal END),
    CONSTRAINT pedido_online_coerente CHECK ((pago_online > 0) = (cobranca_id IS NOT NULL AND metodo_online IS NOT NULL)),
    CONSTRAINT pedido_retirado_pago CHECK ((status = 'RETIRADO') = (retirada_caixa_id IS NOT NULL))
);

CREATE INDEX pedido_cliente_idx ON pedido (cliente_id, criado_em DESC);
CREATE INDEX pedido_status_idx ON pedido (status);
CREATE INDEX pedido_retirada_caixa_idx ON pedido (retirada_caixa_id);

CREATE TABLE pedido_item (
    id             BIGSERIAL     PRIMARY KEY,
    pedido_id      BIGINT        NOT NULL REFERENCES pedido (id),
    produto_id     BIGINT        NOT NULL REFERENCES produto (id),
    quantidade     BIGINT        NOT NULL,
    preco_unitario NUMERIC(12,2) NOT NULL,
    total          NUMERIC(12,2) NOT NULL,
    CONSTRAINT pedido_item_valores CHECK (quantidade > 0 AND preco_unitario > 0 AND total > 0)
);

CREATE INDEX pedido_item_pedido_idx ON pedido_item (pedido_id);

-- Linha do tempo do pedido (estilo iFood): cada mudança de status vira um evento que nunca muda.
CREATE TABLE pedido_evento (
    id         BIGSERIAL   PRIMARY KEY,
    pedido_id  BIGINT      NOT NULL REFERENCES pedido (id),
    status     VARCHAR(20) NOT NULL,
    usuario_id BIGINT      REFERENCES usuario (id),
    criado_em  TIMESTAMP   NOT NULL
);

CREATE INDEX pedido_evento_pedido_idx ON pedido_evento (pedido_id, criado_em);

-- Crédito na loja como livro-razão: + quando o sinal vira crédito, − quando é usado. Saldo = soma.
CREATE TABLE credito_cliente (
    id         BIGSERIAL     PRIMARY KEY,
    cliente_id BIGINT        NOT NULL REFERENCES cliente (id),
    valor      NUMERIC(12,2) NOT NULL,
    motivo     VARCHAR(200)  NOT NULL,
    pedido_id  BIGINT        REFERENCES pedido (id),
    criado_em  TIMESTAMP     NOT NULL,
    CONSTRAINT credito_valor_nao_zero CHECK (valor <> 0)
);

CREATE INDEX credito_cliente_idx ON credito_cliente (cliente_id);

-- Aviso dentro do app. Na Fase 6 ganha o envio por WhatsApp (outbox).
CREATE TABLE notificacao (
    id         BIGSERIAL    PRIMARY KEY,
    usuario_id BIGINT       NOT NULL REFERENCES usuario (id),
    texto      VARCHAR(300) NOT NULL,
    pedido_id  BIGINT       REFERENCES pedido (id),
    lida       BOOLEAN      NOT NULL DEFAULT FALSE,
    criado_em  TIMESTAMP    NOT NULL
);

CREATE INDEX notificacao_usuario_idx ON notificacao (usuario_id, criado_em DESC);

CREATE TRIGGER pedido_item_sem_update_delete
    BEFORE UPDATE OR DELETE ON pedido_item
    FOR EACH ROW EXECUTE FUNCTION registro_imutavel();

CREATE TRIGGER pedido_evento_sem_update_delete
    BEFORE UPDATE OR DELETE ON pedido_evento
    FOR EACH ROW EXECUTE FUNCTION registro_imutavel();

CREATE TRIGGER credito_cliente_sem_update_delete
    BEFORE UPDATE OR DELETE ON credito_cliente
    FOR EACH ROW EXECUTE FUNCTION registro_imutavel();

-- Livro-razão de estoque: o pedido tira (PEDIDO) e, se cancelado ou expirado, devolve (DEVOLUCAO_PEDIDO).
ALTER TABLE movimentacao_estoque ADD COLUMN pedido_id BIGINT REFERENCES pedido (id);
ALTER TABLE movimentacao_estoque DROP CONSTRAINT movimentacao_tipo_valido;
ALTER TABLE movimentacao_estoque DROP CONSTRAINT movimentacao_sinal_coerente;
ALTER TABLE movimentacao_estoque ADD CONSTRAINT movimentacao_tipo_valido CHECK (tipo IN (
    'ENTRADA', 'AJUSTE_POSITIVO', 'AJUSTE_NEGATIVO', 'PERDA', 'VENDA', 'PEDIDO', 'DEVOLUCAO_PEDIDO'));
ALTER TABLE movimentacao_estoque ADD CONSTRAINT movimentacao_sinal_coerente CHECK (
    (tipo IN ('ENTRADA', 'AJUSTE_POSITIVO', 'DEVOLUCAO_PEDIDO') AND quantidade > 0)
    OR (tipo IN ('AJUSTE_NEGATIVO', 'PERDA', 'VENDA', 'PEDIDO') AND quantidade < 0));
ALTER TABLE movimentacao_estoque ADD CONSTRAINT movimentacao_pedido_coerente
    CHECK ((tipo IN ('PEDIDO', 'DEVOLUCAO_PEDIDO')) = (pedido_id IS NOT NULL));

CREATE INDEX movimentacao_pedido_idx ON movimentacao_estoque (pedido_id);
