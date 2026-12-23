-- Fase 7: direito de exclusão (LGPD) e troca de senha (decisão 0009).

-- Cada token leva o número da credencial de quem entrou. Trocar a senha soma 1: tokens antigos param de valer na hora.
ALTER TABLE usuario ADD COLUMN credencial_versao INTEGER NOT NULL DEFAULT 0;

-- Exclusão = anonimizar. A linha continua (vendas, estoque e prontuário apontam para ela), os dados pessoais somem.
ALTER TABLE cliente ADD COLUMN anonimizado_em  TIMESTAMP;
ALTER TABLE cliente ADD COLUMN anonimizado_por BIGINT REFERENCES usuario (id);

ALTER TABLE cliente ALTER COLUMN cpf        DROP NOT NULL;
ALTER TABLE cliente ALTER COLUMN telefone   DROP NOT NULL;
ALTER TABLE cliente ALTER COLUMN cep        DROP NOT NULL;
ALTER TABLE cliente ALTER COLUMN logradouro DROP NOT NULL;
ALTER TABLE cliente ALTER COLUMN numero     DROP NOT NULL;
ALTER TABLE cliente ALTER COLUMN bairro     DROP NOT NULL;
ALTER TABLE cliente ALTER COLUMN cidade     DROP NOT NULL;
ALTER TABLE cliente ALTER COLUMN uf         DROP NOT NULL;

-- Só dois estados possíveis: cadastro completo, ou anonimizado sem nenhum dado pessoal. Meio-termo o banco recusa.
ALTER TABLE cliente ADD CONSTRAINT cliente_completo_ou_anonimizado CHECK (
    (anonimizado_em IS NULL AND anonimizado_por IS NULL
        AND cpf IS NOT NULL AND telefone IS NOT NULL AND cep IS NOT NULL AND logradouro IS NOT NULL
        AND numero IS NOT NULL AND bairro IS NOT NULL AND cidade IS NOT NULL AND uf IS NOT NULL)
    OR (anonimizado_em IS NOT NULL AND anonimizado_por IS NOT NULL AND usuario_id IS NULL
        AND cpf IS NULL AND telefone IS NULL AND email IS NULL AND cep IS NULL AND logradouro IS NULL
        AND numero IS NULL AND complemento IS NULL AND bairro IS NULL AND cidade IS NULL AND uf IS NULL
        AND NOT consentimento_whatsapp AND consentimento_em IS NULL));
