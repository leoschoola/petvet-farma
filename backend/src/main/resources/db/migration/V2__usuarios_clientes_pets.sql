-- V2: quem faz login (usuario), tutores (cliente), raças e pets.
-- Decisão em docs/decisoes/0003-autenticacao-e-perfis.md

CREATE TABLE usuario (
    id         BIGSERIAL    PRIMARY KEY,
    nome       VARCHAR(120) NOT NULL,
    -- Sempre gravado em minúsculas pelo service, então o índice único já impede duplicata por caixa.
    email      VARCHAR(160) NOT NULL,
    senha_hash VARCHAR(100) NOT NULL,
    perfil     VARCHAR(20)  NOT NULL,
    -- Registro no conselho, obrigatório só para veterinários (CHECK abaixo).
    crmv       VARCHAR(20),
    ativo      BOOLEAN      NOT NULL DEFAULT TRUE,
    criado_em  TIMESTAMP    NOT NULL,
    CONSTRAINT usuario_email_unico UNIQUE (email),
    CONSTRAINT usuario_perfil_valido CHECK (perfil IN ('DONO', 'FUNCIONARIO', 'VETERINARIO', 'CLIENTE')),
    CONSTRAINT usuario_crmv_do_veterinario CHECK (perfil <> 'VETERINARIO' OR crmv IS NOT NULL)
);

CREATE TABLE cliente (
    id                      BIGSERIAL    PRIMARY KEY,
    -- Opcional: cliente cadastrado no balcão não tem login. Quando tem, é um só.
    usuario_id              BIGINT       REFERENCES usuario (id),
    nome                    VARCHAR(120) NOT NULL,
    cpf                     VARCHAR(11)  NOT NULL,
    telefone                VARCHAR(11)  NOT NULL,
    email                   VARCHAR(160),
    cep                     VARCHAR(8)   NOT NULL,
    logradouro              VARCHAR(160) NOT NULL,
    numero                  VARCHAR(20)  NOT NULL,
    complemento             VARCHAR(80),
    bairro                  VARCHAR(80)  NOT NULL,
    cidade                  VARCHAR(80)  NOT NULL,
    uf                      VARCHAR(2)   NOT NULL,
    -- LGPD: consentimento para mensagens de WhatsApp e quando foi dado.
    consentimento_whatsapp  BOOLEAN      NOT NULL DEFAULT FALSE,
    consentimento_em        TIMESTAMP,
    criado_em               TIMESTAMP    NOT NULL,
    CONSTRAINT cliente_cpf_unico UNIQUE (cpf),
    CONSTRAINT cliente_usuario_unico UNIQUE (usuario_id)
);

-- A busca do balcão é por começo do CPF ou parte do nome.
CREATE INDEX cliente_nome_idx ON cliente (LOWER(nome));

CREATE TABLE raca (
    id      BIGSERIAL   PRIMARY KEY,
    especie VARCHAR(4)  NOT NULL,
    nome    VARCHAR(80) NOT NULL,
    CONSTRAINT raca_especie_valida CHECK (especie IN ('CAO', 'GATO')),
    CONSTRAINT raca_unica UNIQUE (especie, nome)
);

CREATE TABLE pet (
    id              BIGSERIAL   PRIMARY KEY,
    cliente_id      BIGINT      NOT NULL REFERENCES cliente (id),
    nome            VARCHAR(60) NOT NULL,
    especie         VARCHAR(4)  NOT NULL,
    raca_id         BIGINT      NOT NULL REFERENCES raca (id),
    sexo            VARCHAR(5)  NOT NULL,
    data_nascimento DATE        NOT NULL,
    castrado        BOOLEAN     NOT NULL DEFAULT FALSE,
    -- Pet nunca é apagado: o prontuário dele precisa ser guardado por 5 anos (fase 5).
    ativo           BOOLEAN     NOT NULL DEFAULT TRUE,
    criado_em       TIMESTAMP   NOT NULL,
    -- A loja só atende cães e gatos: a regra também vive no banco.
    CONSTRAINT pet_especie_valida CHECK (especie IN ('CAO', 'GATO')),
    CONSTRAINT pet_sexo_valido CHECK (sexo IN ('MACHO', 'FEMEA'))
);

CREATE INDEX pet_cliente_idx ON pet (cliente_id);

-- Raças: dados de referência, valem em todos os ambientes.
INSERT INTO raca (especie, nome) VALUES
    ('CAO', 'SRD (sem raça definida)'), ('CAO', 'Beagle'), ('CAO', 'Border Collie'), ('CAO', 'Boxer'),
    ('CAO', 'Buldogue Francês'), ('CAO', 'Buldogue Inglês'), ('CAO', 'Chihuahua'), ('CAO', 'Cocker Spaniel'),
    ('CAO', 'Dachshund'), ('CAO', 'Dálmata'), ('CAO', 'Golden Retriever'), ('CAO', 'Husky Siberiano'),
    ('CAO', 'Labrador Retriever'), ('CAO', 'Lhasa Apso'), ('CAO', 'Maltês'), ('CAO', 'Pastor Alemão'),
    ('CAO', 'Pinscher'), ('CAO', 'Pit Bull'), ('CAO', 'Poodle'), ('CAO', 'Pug'), ('CAO', 'Rottweiler'),
    ('CAO', 'Schnauzer'), ('CAO', 'Shih Tzu'), ('CAO', 'Spitz Alemão'), ('CAO', 'Yorkshire Terrier'),
    ('GATO', 'SRD (sem raça definida)'), ('GATO', 'Angorá'), ('GATO', 'Bengal'), ('GATO', 'British Shorthair'),
    ('GATO', 'Exótico'), ('GATO', 'Maine Coon'), ('GATO', 'Persa'), ('GATO', 'Ragdoll'), ('GATO', 'Siamês'),
    ('GATO', 'Sphynx');
