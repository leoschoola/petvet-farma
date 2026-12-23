-- Fase 5: clínica. Prontuário SOAP (rascunho → assinado → só adendo), vacinas, receitas, termos e exames
-- terceirizados. Res. CFMV 1.321/2020 (alterada pela 1.653/2025): o registro assinado não muda e é guardado
-- por 5 anos. Por isso quase tudo aqui é imutável também no banco, não só no código.

-- Remédio controlado (Portaria MAPA 837/2025): a notificação de receita sai do sistema do MAPA;
-- aqui guardamos o número dela. Controlado sempre exige receita.
ALTER TABLE produto ADD COLUMN controlado BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE produto ADD CONSTRAINT produto_controlado_exige_receita CHECK (NOT controlado OR exige_receita);

-- O que toda veterinária precisa ver no topo da ficha, mesmo sem ter atendido o pet antes (gap P2).
-- É uma ficha viva (muda quando a alergia é descoberta), por isso não é imutável.
CREATE TABLE ficha_clinica (
    pet_id           BIGINT        PRIMARY KEY REFERENCES pet (id),
    alergias         VARCHAR(500),
    problemas_ativos VARCHAR(500),
    uso_continuo     VARCHAR(500),
    pendencias       VARCHAR(500),
    atualizado_por   BIGINT        NOT NULL REFERENCES usuario (id),
    atualizado_em    TIMESTAMP     NOT NULL,
    -- Trava otimista: duas telas editando os alertas não apagam a alergia uma da outra.
    versao           BIGINT        NOT NULL DEFAULT 0
);

-- Termo de consentimento: assinado ou recusado pelo tutor. Recusa exige duas testemunhas.
CREATE TABLE termo_consentimento (
    id               BIGSERIAL     PRIMARY KEY,
    pet_id           BIGINT        NOT NULL REFERENCES pet (id),
    tipo             VARCHAR(10)   NOT NULL,
    procedimento     VARCHAR(200)  NOT NULL,
    riscos           VARCHAR(2000) NOT NULL,
    status           VARCHAR(10)   NOT NULL,
    responsavel_nome VARCHAR(120)  NOT NULL,
    testemunha1      VARCHAR(120),
    testemunha2      VARCHAR(120),
    registrado_por   BIGINT        NOT NULL REFERENCES usuario (id),
    registrado_em    TIMESTAMP     NOT NULL,
    CONSTRAINT termo_tipo_valido CHECK (tipo IN ('ANESTESIA', 'CIRURGIA', 'EUTANASIA')),
    CONSTRAINT termo_status_valido CHECK (status IN ('ASSINADO', 'RECUSADO')),
    CONSTRAINT termo_recusa_com_testemunhas CHECK (status = 'ASSINADO' OR (testemunha1 IS NOT NULL AND testemunha2 IS NOT NULL))
);
CREATE INDEX termo_pet_idx ON termo_consentimento (pet_id);
CREATE TRIGGER termo_sem_update_delete BEFORE UPDATE OR DELETE ON termo_consentimento
    FOR EACH ROW EXECUTE FUNCTION registro_imutavel();

-- Atendimento no formato SOAP: Subjetivo (o que o tutor conta), Objetivo (exame físico),
-- Avaliação (diagnóstico) e Plano. "versao" é a trava otimista do rascunho (duas abas editando).
CREATE TABLE atendimento (
    id               BIGSERIAL     PRIMARY KEY,
    pet_id           BIGINT        NOT NULL REFERENCES pet (id),
    veterinario_id   BIGINT        NOT NULL REFERENCES usuario (id),
    tipo             VARCHAR(10)   NOT NULL,
    status           VARCHAR(10)   NOT NULL,
    termo_id         BIGINT        REFERENCES termo_consentimento (id),
    queixa           VARCHAR(500),
    subjetivo        TEXT,
    objetivo         TEXT,
    peso_kg          NUMERIC(5,2),
    temperatura      NUMERIC(3,1),
    avaliacao        TEXT,
    plano            TEXT,
    proximos_passos  VARCHAR(1000),
    iniciado_em      TIMESTAMP     NOT NULL,
    atualizado_em    TIMESTAMP     NOT NULL,
    assinado_em      TIMESTAMP,
    crmv_assinatura  VARCHAR(20),
    -- Retrato do paciente no momento da assinatura: renomear o cadastro depois não muda o documento.
    paciente_nome    VARCHAR(80),
    paciente_descricao VARCHAR(120),
    tutor_nome       VARCHAR(120),
    versao           BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT atendimento_tipo_valido CHECK (tipo IN ('CONSULTA', 'RETORNO', 'VACINACAO', 'CIRURGIA', 'EUTANASIA')),
    CONSTRAINT atendimento_status_valido CHECK (status IN ('RASCUNHO', 'ASSINADO')),
    CONSTRAINT atendimento_peso CHECK (peso_kg IS NULL OR peso_kg > 0),
    CONSTRAINT atendimento_temperatura CHECK (temperatura IS NULL OR temperatura BETWEEN 30 AND 45),
    -- Assinado = completo: avaliação, plano, próximos passos, quem assinou e quando.
    CONSTRAINT atendimento_assinado_completo CHECK (status = 'RASCUNHO' OR (assinado_em IS NOT NULL
        AND crmv_assinatura IS NOT NULL AND avaliacao IS NOT NULL AND plano IS NOT NULL AND proximos_passos IS NOT NULL
        AND paciente_nome IS NOT NULL AND paciente_descricao IS NOT NULL AND tutor_nome IS NOT NULL)),
    -- Cirurgia e eutanásia só com termo (a regra "assinado e do mesmo pet" fica no service).
    CONSTRAINT atendimento_procedimento_com_termo CHECK (tipo NOT IN ('CIRURGIA', 'EUTANASIA')
        OR status = 'RASCUNHO' OR termo_id IS NOT NULL)
);
CREATE INDEX atendimento_pet_idx ON atendimento (pet_id, iniciado_em DESC);
-- Cada termo autoriza um procedimento só: a castração de 2026 não vale para a cirurgia de 2028.
CREATE UNIQUE INDEX atendimento_termo_unico ON atendimento (termo_id) WHERE termo_id IS NOT NULL;
CREATE INDEX atendimento_rascunho_idx ON atendimento (veterinario_id) WHERE status = 'RASCUNHO';

-- Prontuário nunca é apagado; depois de assinado, também não muda.
CREATE FUNCTION atendimento_protegido() RETURNS trigger AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        RAISE EXCEPTION 'prontuário não pode ser apagado (guarda obrigatória de 5 anos)';
    END IF;
    IF OLD.status = 'ASSINADO' THEN
        RAISE EXCEPTION 'prontuário assinado não muda: registre um adendo';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;
CREATE TRIGGER atendimento_protegido BEFORE UPDATE OR DELETE ON atendimento
    FOR EACH ROW EXECUTE FUNCTION atendimento_protegido();

-- Filhos do atendimento (receita, exames pedidos) só mudam enquanto ele é rascunho.
CREATE FUNCTION filho_de_rascunho() RETURNS trigger AS $$
DECLARE
    pai_status VARCHAR(10);
BEGIN
    SELECT status INTO pai_status FROM atendimento
     WHERE id = (CASE WHEN TG_OP = 'DELETE' THEN OLD.atendimento_id ELSE NEW.atendimento_id END);
    IF pai_status = 'ASSINADO' THEN
        RAISE EXCEPTION '% de prontuário assinado não muda', TG_TABLE_NAME;
    END IF;
    RETURN CASE WHEN TG_OP = 'DELETE' THEN OLD ELSE NEW END;
END;
$$ LANGUAGE plpgsql;

CREATE TABLE atendimento_adendo (
    id             BIGSERIAL     PRIMARY KEY,
    atendimento_id BIGINT        NOT NULL REFERENCES atendimento (id),
    texto          VARCHAR(2000) NOT NULL,
    autor_id       BIGINT        NOT NULL REFERENCES usuario (id),
    crmv           VARCHAR(20)   NOT NULL,
    criado_em      TIMESTAMP     NOT NULL
);
CREATE INDEX adendo_atendimento_idx ON atendimento_adendo (atendimento_id);
CREATE TRIGGER adendo_sem_update_delete BEFORE UPDATE OR DELETE ON atendimento_adendo
    FOR EACH ROW EXECUTE FUNCTION registro_imutavel();

-- Receita: produto do catálogo, quantidade e como dar. Controlado leva o número da notificação do MAPA.
CREATE TABLE prescricao_item (
    id                 BIGSERIAL    PRIMARY KEY,
    atendimento_id     BIGINT       NOT NULL REFERENCES atendimento (id),
    produto_id         BIGINT       NOT NULL REFERENCES produto (id),
    produto_nome       VARCHAR(120) NOT NULL, -- retrato: renomear o produto não reescreve a receita
    quantidade         BIGINT       NOT NULL,
    posologia          VARCHAR(300) NOT NULL,
    numero_notificacao VARCHAR(30),
    CONSTRAINT prescricao_quantidade_positiva CHECK (quantidade > 0)
);
CREATE INDEX prescricao_atendimento_idx ON prescricao_item (atendimento_id);
CREATE TRIGGER prescricao_so_no_rascunho BEFORE INSERT OR UPDATE OR DELETE ON prescricao_item
    FOR EACH ROW EXECUTE FUNCTION filho_de_rascunho();

-- Cada receita sai do balcão uma vez só: o índice único impede vender duas vezes a mesma receita,
-- mesmo com dois caixas clicando ao mesmo tempo.
ALTER TABLE venda_item ADD COLUMN prescricao_item_id BIGINT REFERENCES prescricao_item (id);
CREATE UNIQUE INDEX venda_item_receita_unica ON venda_item (prescricao_item_id) WHERE prescricao_item_id IS NOT NULL;

-- Vacinas. Imutáveis: errou, anula (com motivo) e registra de novo; a anulada fica no histórico.
CREATE TABLE vacina_aplicada (
    id             BIGSERIAL    PRIMARY KEY,
    pet_id         BIGINT       NOT NULL REFERENCES pet (id),
    tipo           VARCHAR(15)  NOT NULL,
    -- Vacinas que se substituem (V8 e V10, V4 e V5) têm o mesmo grupo: uma renova o lembrete da outra.
    grupo          VARCHAR(25)  NOT NULL,
    aplicada_em    DATE         NOT NULL,
    proxima_dose   DATE,
    lote           VARCHAR(40),
    na_loja        BOOLEAN      NOT NULL,
    registrado_por BIGINT       NOT NULL REFERENCES usuario (id),
    registrado_em  TIMESTAMP    NOT NULL,
    CONSTRAINT vacina_tipo_valido CHECK (tipo IN ('V8', 'V10', 'ANTIRRABICA', 'GRIPE_CANINA', 'GIARDIA', 'V4', 'V5', 'FELV')),
    CONSTRAINT vacina_proxima_depois CHECK (proxima_dose IS NULL OR proxima_dose > aplicada_em)
);
CREATE INDEX vacina_pet_idx ON vacina_aplicada (pet_id, grupo, aplicada_em DESC);
CREATE INDEX vacina_proxima_idx ON vacina_aplicada (proxima_dose);
CREATE TRIGGER vacina_sem_update_delete BEFORE UPDATE OR DELETE ON vacina_aplicada
    FOR EACH ROW EXECUTE FUNCTION registro_imutavel();

CREATE TABLE vacina_anulacao (
    vacina_id   BIGINT       PRIMARY KEY REFERENCES vacina_aplicada (id),
    motivo      VARCHAR(200) NOT NULL,
    anulada_por BIGINT       NOT NULL REFERENCES usuario (id),
    anulada_em  TIMESTAMP    NOT NULL
);
CREATE TRIGGER vacina_anulacao_sem_update_delete BEFORE UPDATE OR DELETE ON vacina_anulacao
    FOR EACH ROW EXECUTE FUNCTION registro_imutavel();

-- Exames terceirizados (ultrassom, raio-X). Preço de tabela para o cliente; o custo do parceiro o dono
-- confere depois. Só aí o exame entra na margem.
CREATE TABLE exame_tipo (
    id    BIGSERIAL     PRIMARY KEY,
    nome  VARCHAR(80)   NOT NULL UNIQUE,
    preco NUMERIC(10,2) NOT NULL,
    ativo BOOLEAN       NOT NULL DEFAULT TRUE,
    CONSTRAINT exame_tipo_preco CHECK (preco > 0)
);
INSERT INTO exame_tipo (nome, preco) VALUES
    ('Ultrassom abdominal', 180.00), ('Raio-X (2 incidências)', 150.00), ('Ecocardiograma', 250.00);

CREATE TABLE parceiro_exame (
    id        BIGSERIAL    PRIMARY KEY,
    nome      VARCHAR(120) NOT NULL UNIQUE,
    telefone  VARCHAR(11),
    ativo     BOOLEAN      NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMP    NOT NULL
);

CREATE TABLE pedido_exame (
    id                   BIGSERIAL     PRIMARY KEY,
    atendimento_id       BIGINT        NOT NULL REFERENCES atendimento (id),
    exame_tipo_id        BIGINT        NOT NULL REFERENCES exame_tipo (id),
    parceiro_indicado_id BIGINT        NOT NULL REFERENCES parceiro_exame (id),
    valor_cobrado        NUMERIC(10,2) NOT NULL,
    status               VARCHAR(10)   NOT NULL,
    parceiro_id          BIGINT        REFERENCES parceiro_exame (id),
    custo                NUMERIC(10,2),
    conferido_por        BIGINT        REFERENCES usuario (id),
    conferido_em         TIMESTAMP,
    CONSTRAINT pedido_exame_status_valido CHECK (status IN ('A_CONFERIR', 'CONFERIDO')),
    CONSTRAINT pedido_exame_conferencia CHECK (
        (status = 'A_CONFERIR' AND parceiro_id IS NULL AND custo IS NULL AND conferido_por IS NULL AND conferido_em IS NULL)
     OR (status = 'CONFERIDO' AND parceiro_id IS NOT NULL AND custo IS NOT NULL AND custo >= 0
         AND conferido_por IS NOT NULL AND conferido_em IS NOT NULL))
);
CREATE INDEX pedido_exame_status_idx ON pedido_exame (status);

-- Pedido de exame: entra e sai enquanto o atendimento é rascunho; depois só a conferência (uma vez).
CREATE FUNCTION pedido_exame_regras() RETURNS trigger AS $$
BEGIN
    IF TG_OP = 'UPDATE' THEN
        IF OLD.status = 'CONFERIDO' THEN
            RAISE EXCEPTION 'exame já conferido não muda';
        END IF;
        IF NEW.atendimento_id <> OLD.atendimento_id OR NEW.exame_tipo_id <> OLD.exame_tipo_id
           OR NEW.parceiro_indicado_id <> OLD.parceiro_indicado_id OR NEW.valor_cobrado <> OLD.valor_cobrado THEN
            RAISE EXCEPTION 'o pedido de exame só aceita a conferência';
        END IF;
        RETURN NEW;
    END IF;
    RETURN NULL; -- não chega aqui: INSERT e DELETE passam por filho_de_rascunho
END;
$$ LANGUAGE plpgsql;
CREATE TRIGGER pedido_exame_so_no_rascunho BEFORE INSERT OR DELETE ON pedido_exame
    FOR EACH ROW EXECUTE FUNCTION filho_de_rascunho();
CREATE TRIGGER pedido_exame_so_conferencia BEFORE UPDATE ON pedido_exame
    FOR EACH ROW EXECUTE FUNCTION pedido_exame_regras();
