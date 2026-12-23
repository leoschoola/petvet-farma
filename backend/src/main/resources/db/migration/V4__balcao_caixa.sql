-- Fase 3: venda no balcão, caixa diário e taxas de cartão (decisão 0005).

-- Registro imutável genérico: venda, item e lançamento de caixa nunca mudam depois de gravados.
CREATE FUNCTION registro_imutavel() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION '% é imutável: registre um estorno ou um novo lançamento', TG_TABLE_NAME;
END;
$$ LANGUAGE plpgsql;

-- Taxa que a maquininha cobra, por forma e número de parcelas. Só o dono vê.
CREATE TABLE taxa_cartao (
    id         BIGSERIAL     PRIMARY KEY,
    forma      VARCHAR(10)   NOT NULL,
    parcelas   SMALLINT      NOT NULL,
    percentual NUMERIC(5,2)  NOT NULL,
    CONSTRAINT taxa_cartao_unica UNIQUE (forma, parcelas),
    CONSTRAINT taxa_cartao_forma CHECK (forma IN ('DEBITO', 'CREDITO')),
    CONSTRAINT taxa_cartao_parcelas CHECK (
        (forma = 'DEBITO' AND parcelas = 1) OR (forma = 'CREDITO' AND parcelas BETWEEN 1 AND 12)),
    CONSTRAINT taxa_cartao_percentual CHECK (percentual >= 0 AND percentual < 100)
);

INSERT INTO taxa_cartao (forma, parcelas, percentual) VALUES
    ('DEBITO', 1, 1.99),
    ('CREDITO', 1, 3.49), ('CREDITO', 2, 5.39), ('CREDITO', 3, 6.09), ('CREDITO', 4, 6.79),
    ('CREDITO', 5, 7.49), ('CREDITO', 6, 8.19), ('CREDITO', 7, 8.89), ('CREDITO', 8, 9.59),
    ('CREDITO', 9, 10.29), ('CREDITO', 10, 10.99), ('CREDITO', 11, 11.69), ('CREDITO', 12, 12.39);

CREATE TABLE caixa (
    id             BIGSERIAL     PRIMARY KEY,
    status         VARCHAR(10)   NOT NULL,
    aberto_por     BIGINT        NOT NULL REFERENCES usuario (id),
    aberto_em      TIMESTAMP     NOT NULL,
    valor_abertura NUMERIC(12,2) NOT NULL,
    fechado_por    BIGINT        REFERENCES usuario (id),
    fechado_em     TIMESTAMP,
    valor_esperado NUMERIC(12,2),
    valor_contado  NUMERIC(12,2),
    diferenca      NUMERIC(12,2),
    justificativa  VARCHAR(200),
    CONSTRAINT caixa_status CHECK (status IN ('ABERTO', 'FECHADO')),
    CONSTRAINT caixa_abertura_positiva CHECK (valor_abertura >= 0),
    CONSTRAINT caixa_fechamento_coerente CHECK (
        (status = 'ABERTO' AND fechado_em IS NULL AND valor_contado IS NULL)
        OR (status = 'FECHADO' AND fechado_em IS NOT NULL AND fechado_por IS NOT NULL
            AND valor_esperado IS NOT NULL AND valor_contado >= 0
            AND diferenca = valor_contado - valor_esperado))
);

-- No máximo um caixa aberto: índice único só nas linhas com status ABERTO (índice parcial).
CREATE UNIQUE INDEX caixa_um_aberto ON caixa (status) WHERE status = 'ABERTO';

-- Sangria (retirada de dinheiro) e suprimento (reforço de troco).
CREATE TABLE caixa_lancamento (
    id         BIGSERIAL     PRIMARY KEY,
    caixa_id   BIGINT        NOT NULL REFERENCES caixa (id),
    tipo       VARCHAR(12)   NOT NULL,
    valor      NUMERIC(12,2) NOT NULL,
    motivo     VARCHAR(200)  NOT NULL,
    usuario_id BIGINT        NOT NULL REFERENCES usuario (id),
    criado_em  TIMESTAMP     NOT NULL,
    CONSTRAINT caixa_lancamento_tipo CHECK (tipo IN ('SANGRIA', 'SUPRIMENTO')),
    CONSTRAINT caixa_lancamento_valor CHECK (valor > 0)
);

CREATE INDEX caixa_lancamento_caixa_idx ON caixa_lancamento (caixa_id);

CREATE TRIGGER caixa_lancamento_sem_update_delete
    BEFORE UPDATE OR DELETE ON caixa_lancamento
    FOR EACH ROW EXECUTE FUNCTION registro_imutavel();

CREATE TABLE venda (
    id              BIGSERIAL     PRIMARY KEY,
    caixa_id        BIGINT        NOT NULL REFERENCES caixa (id),
    cliente_id      BIGINT        REFERENCES cliente (id),
    vendedor_id     BIGINT        NOT NULL REFERENCES usuario (id),
    criado_em       TIMESTAMP     NOT NULL,
    subtotal        NUMERIC(12,2) NOT NULL,
    desconto        NUMERIC(12,2) NOT NULL,
    total           NUMERIC(12,2) NOT NULL,
    forma_pagamento VARCHAR(10)   NOT NULL,
    parcelas        SMALLINT      NOT NULL,
    valor_recebido  NUMERIC(12,2),
    troco           NUMERIC(12,2),
    taxa_percentual NUMERIC(5,2)  NOT NULL,
    taxa_valor      NUMERIC(12,2) NOT NULL,
    CONSTRAINT venda_valores CHECK (subtotal > 0 AND desconto >= 0 AND total > 0 AND total = subtotal - desconto),
    CONSTRAINT venda_forma CHECK (forma_pagamento IN ('DINHEIRO', 'PIX', 'DEBITO', 'CREDITO')),
    CONSTRAINT venda_parcelas CHECK (parcelas BETWEEN 1 AND 12 AND (parcelas = 1 OR forma_pagamento = 'CREDITO')),
    CONSTRAINT venda_troco CHECK (
        (forma_pagamento = 'DINHEIRO' AND valor_recebido IS NOT NULL AND troco = valor_recebido - total AND troco >= 0)
        OR (forma_pagamento <> 'DINHEIRO' AND valor_recebido IS NULL AND troco IS NULL)),
    CONSTRAINT venda_taxa CHECK (taxa_percentual >= 0 AND taxa_valor >= 0)
);

CREATE INDEX venda_caixa_idx ON venda (caixa_id);
CREATE INDEX venda_cliente_idx ON venda (cliente_id, criado_em DESC);

CREATE TABLE venda_item (
    id                BIGSERIAL     PRIMARY KEY,
    venda_id          BIGINT        NOT NULL REFERENCES venda (id),
    produto_id        BIGINT        NOT NULL REFERENCES produto (id),
    -- Unidades, ou gramas no granel (como no estoque).
    quantidade        BIGINT        NOT NULL,
    -- Preço do dia: por unidade, ou por kg no granel.
    preco_unitario    NUMERIC(12,2) NOT NULL,
    total             NUMERIC(12,2) NOT NULL,
    receita_conferida BOOLEAN       NOT NULL,
    CONSTRAINT venda_item_valores CHECK (quantidade > 0 AND preco_unitario > 0 AND total > 0)
);

CREATE INDEX venda_item_venda_idx ON venda_item (venda_id);

CREATE TRIGGER venda_sem_update_delete
    BEFORE UPDATE OR DELETE ON venda
    FOR EACH ROW EXECUTE FUNCTION registro_imutavel();

CREATE TRIGGER venda_item_sem_update_delete
    BEFORE UPDATE OR DELETE ON venda_item
    FOR EACH ROW EXECUTE FUNCTION registro_imutavel();

-- O livro-razão de estoque ganha o tipo VENDA, sempre ligado à venda que o causou.
ALTER TABLE movimentacao_estoque ADD COLUMN venda_id BIGINT REFERENCES venda (id);
ALTER TABLE movimentacao_estoque DROP CONSTRAINT movimentacao_tipo_valido;
ALTER TABLE movimentacao_estoque DROP CONSTRAINT movimentacao_sinal_coerente;
ALTER TABLE movimentacao_estoque ADD CONSTRAINT movimentacao_tipo_valido
    CHECK (tipo IN ('ENTRADA', 'AJUSTE_POSITIVO', 'AJUSTE_NEGATIVO', 'PERDA', 'VENDA'));
ALTER TABLE movimentacao_estoque ADD CONSTRAINT movimentacao_sinal_coerente CHECK (
    (tipo IN ('ENTRADA', 'AJUSTE_POSITIVO') AND quantidade > 0)
    OR (tipo IN ('AJUSTE_NEGATIVO', 'PERDA', 'VENDA') AND quantidade < 0));
ALTER TABLE movimentacao_estoque ADD CONSTRAINT movimentacao_venda_coerente
    CHECK ((tipo = 'VENDA') = (venda_id IS NOT NULL));

CREATE INDEX movimentacao_venda_idx ON movimentacao_estoque (venda_id);
