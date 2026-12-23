-- V3: catálogo (categoria, produto, foto) e estoque (lote, movimentação).
-- Decisão em docs/decisoes/0004-catalogo-e-estoque.md

CREATE TABLE categoria (
    id   BIGSERIAL   PRIMARY KEY,
    nome VARCHAR(60) NOT NULL,
    CONSTRAINT categoria_nome_unico UNIQUE (nome)
);

INSERT INTO categoria (nome) VALUES
    ('Ração'), ('Petiscos'), ('Higiene'), ('Acessórios'), ('Brinquedos'),
    ('Antipulgas e vermífugos'), ('Medicamentos');

CREATE TABLE produto (
    id             BIGSERIAL     PRIMARY KEY,
    nome           VARCHAR(120)  NOT NULL,
    descricao      VARCHAR(500),
    categoria_id   BIGINT        NOT NULL REFERENCES categoria (id),
    -- GTIN (EAN-13 e parecidos). Opcional: ração a granel não tem código.
    codigo_barras  VARCHAR(14),
    -- Para quem é o produto. NULL = cães e gatos.
    especie        VARCHAR(4),
    -- UNIDADE: preço por unidade, quantidade em unidades. GRANEL: preço por kg, quantidade em gramas.
    tipo_venda     VARCHAR(10)   NOT NULL,
    preco          NUMERIC(12,2) NOT NULL,
    exige_receita  BOOLEAN       NOT NULL DEFAULT FALSE,
    -- Se TRUE, toda entrada precisa de lote e validade.
    controla_validade BOOLEAN    NOT NULL DEFAULT FALSE,
    -- Abaixo disso o produto entra no alerta de reposição (na unidade base).
    estoque_minimo BIGINT        NOT NULL DEFAULT 0,
    ativo          BOOLEAN       NOT NULL DEFAULT TRUE,
    criado_em      TIMESTAMP     NOT NULL,
    CONSTRAINT produto_codigo_barras_unico UNIQUE (codigo_barras),
    CONSTRAINT produto_codigo_barras_digitos CHECK (codigo_barras ~ '^[0-9]{8}$|^[0-9]{12,14}$'),
    CONSTRAINT produto_especie_valida CHECK (especie IN ('CAO', 'GATO')),
    CONSTRAINT produto_tipo_venda_valido CHECK (tipo_venda IN ('UNIDADE', 'GRANEL')),
    CONSTRAINT produto_preco_positivo CHECK (preco > 0),
    CONSTRAINT produto_estoque_minimo_positivo CHECK (estoque_minimo >= 0)
);

CREATE INDEX produto_categoria_idx ON produto (categoria_id);

-- Foto separada do produto: listar o catálogo não carrega os bytes das imagens.
CREATE TABLE produto_imagem (
    produto_id    BIGINT      PRIMARY KEY REFERENCES produto (id),
    tipo          VARCHAR(20) NOT NULL,
    conteudo      BYTEA       NOT NULL,
    atualizado_em TIMESTAMP   NOT NULL,
    CONSTRAINT produto_imagem_tipo_valido CHECK (tipo IN ('image/jpeg', 'image/png', 'image/webp'))
);

CREATE TABLE lote (
    id               BIGSERIAL   PRIMARY KEY,
    produto_id       BIGINT      NOT NULL REFERENCES produto (id),
    -- Código impresso na embalagem. Para produto sem controle de validade, o lote 'SEM-LOTE'.
    codigo           VARCHAR(40) NOT NULL,
    validade         DATE,
    -- Projeção do livro-razão, atualizada na mesma transação de cada movimentação.
    quantidade_atual BIGINT      NOT NULL DEFAULT 0,
    criado_em        TIMESTAMP   NOT NULL,
    CONSTRAINT lote_codigo_unico_no_produto UNIQUE (produto_id, codigo),
    CONSTRAINT lote_quantidade_nao_negativa CHECK (quantidade_atual >= 0)
);

-- FEFO: "lotes deste produto com saldo, do que vence antes para o que vence depois".
CREATE INDEX lote_fefo_idx ON lote (produto_id, validade);

CREATE TABLE movimentacao_estoque (
    id             BIGSERIAL     PRIMARY KEY,
    produto_id     BIGINT        NOT NULL REFERENCES produto (id),
    lote_id        BIGINT        NOT NULL REFERENCES lote (id),
    tipo           VARCHAR(20)   NOT NULL,
    -- Positiva para entrada, negativa para saída. Nunca zero.
    quantidade     BIGINT        NOT NULL,
    -- Custo de compra por unidade (ou por kg no granel). Só nas entradas.
    custo_unitario NUMERIC(12,2),
    motivo         VARCHAR(200),
    usuario_id     BIGINT        NOT NULL REFERENCES usuario (id),
    criado_em      TIMESTAMP     NOT NULL,
    CONSTRAINT movimentacao_tipo_valido CHECK (tipo IN ('ENTRADA', 'AJUSTE_POSITIVO', 'AJUSTE_NEGATIVO', 'PERDA')),
    CONSTRAINT movimentacao_quantidade_nao_zero CHECK (quantidade <> 0),
    CONSTRAINT movimentacao_sinal_coerente CHECK (
        (tipo IN ('ENTRADA', 'AJUSTE_POSITIVO') AND quantidade > 0)
        OR (tipo IN ('AJUSTE_NEGATIVO', 'PERDA') AND quantidade < 0)),
    CONSTRAINT movimentacao_custo_positivo CHECK (custo_unitario IS NULL OR custo_unitario >= 0)
);

CREATE INDEX movimentacao_produto_idx ON movimentacao_estoque (produto_id, criado_em DESC);

-- Livro-razão imutável: o banco recusa alterar ou apagar uma movimentação, venha de onde vier.
CREATE FUNCTION movimentacao_estoque_imutavel() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'movimentacao_estoque é imutável: lance uma nova movimentação para corrigir';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER movimentacao_estoque_sem_update_delete
    BEFORE UPDATE OR DELETE ON movimentacao_estoque
    FOR EACH ROW EXECUTE FUNCTION movimentacao_estoque_imutavel();
