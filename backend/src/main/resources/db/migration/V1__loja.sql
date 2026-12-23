-- V1: dados públicos da loja.
-- Regra do projeto: uma migração aplicada nunca é editada. Mudou o schema? Crie a V2, V3...
-- O Flyway guarda o checksum de cada arquivo na tabela flyway_schema_history e recusa subir
-- se uma migração antiga mudou.

CREATE TABLE loja (
    id                    BIGINT       PRIMARY KEY,
    nome                  VARCHAR(120) NOT NULL,
    logradouro            VARCHAR(160) NOT NULL,
    numero                VARCHAR(20)  NOT NULL,
    bairro                VARCHAR(80)  NOT NULL,
    cidade                VARCHAR(80)  NOT NULL,
    uf                    VARCHAR(2)   NOT NULL,
    cep                   VARCHAR(8)   NOT NULL,
    telefone              VARCHAR(13)  NOT NULL,
    whatsapp              VARCHAR(15)  NOT NULL,
    instagram             VARCHAR(60)  NOT NULL,
    horario_funcionamento VARCHAR(120) NOT NULL,
    latitude              NUMERIC(9, 6) NOT NULL,
    longitude             NUMERIC(9, 6) NOT NULL,
    -- Garante a linha única: qualquer tentativa de inserir uma segunda loja falha no banco.
    CONSTRAINT loja_linha_unica CHECK (id = 1)
);

-- Dados reais da loja (não são dados de demonstração: valem também em produção).
-- Latitude e longitude aproximadas do endereço, usadas na fase 4 para o raio de entrega de 3 km.
INSERT INTO loja (id, nome, logradouro, numero, bairro, cidade, uf, cep, telefone, whatsapp, instagram,
                  horario_funcionamento, latitude, longitude)
VALUES (1, 'PetVet Farma', 'Rua José Barros Magaldi', '15', 'Jardim São João', 'São Paulo', 'SP', '05815000',
        '1158510836', '551158510836', 'petvetfarma', 'Segunda a sábado, das 9h às 19h', -23.661000, -46.772000);
