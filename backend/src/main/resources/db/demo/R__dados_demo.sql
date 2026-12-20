-- Dados de demonstração: só no profile dev (application-dev.properties).
-- "R__" = migração repetível: o Flyway roda de novo sempre que este arquivo muda,
-- por isso cada INSERT usa ON CONFLICT DO NOTHING.
-- Senha de todas as contas: senha123 (hash BCrypt abaixo).

INSERT INTO usuario (nome, email, senha_hash, perfil, crmv, ativo, criado_em) VALUES
    ('Marcos (dono)', 'dono@petvetfarma.dev', '$2b$10$WRlUy/BSEAASujXJmElwEuVAPDbf0QyWtixH40JIMNy86hLXbpqJ6', 'DONO', NULL, TRUE, NOW()),
    ('Bruno', 'bruno@petvetfarma.dev', '$2b$10$WRlUy/BSEAASujXJmElwEuVAPDbf0QyWtixH40JIMNy86hLXbpqJ6', 'FUNCIONARIO', NULL, TRUE, NOW()),
    ('Dra. Paula Reis', 'paula@petvetfarma.dev', '$2b$10$WRlUy/BSEAASujXJmElwEuVAPDbf0QyWtixH40JIMNy86hLXbpqJ6', 'VETERINARIO', 'CRMV-SP 00000', TRUE, NOW()),
    ('Ana Souza', 'ana@petvetfarma.dev', '$2b$10$WRlUy/BSEAASujXJmElwEuVAPDbf0QyWtixH40JIMNy86hLXbpqJ6', 'CLIENTE', NULL, TRUE, NOW())
ON CONFLICT (email) DO NOTHING;

INSERT INTO cliente (usuario_id, nome, cpf, telefone, email, cep, logradouro, numero, complemento, bairro, cidade, uf,
                     consentimento_whatsapp, consentimento_em, criado_em)
SELECT u.id, 'Ana Souza', '12345678909', '11900000001', 'ana@petvetfarma.dev', '05815000', 'Rua José Barros Magaldi',
       '120', NULL, 'Jardim São João', 'São Paulo', 'SP', TRUE, NOW(), NOW()
FROM usuario u WHERE u.email = 'ana@petvetfarma.dev'
ON CONFLICT (cpf) DO NOTHING;

-- Cliente cadastrado no balcão, sem conta no app.
INSERT INTO cliente (usuario_id, nome, cpf, telefone, email, cep, logradouro, numero, complemento, bairro, cidade, uf,
                     consentimento_whatsapp, consentimento_em, criado_em)
VALUES (NULL, 'Carlos Lima', '52998224725', '11900000002', NULL, '05815000', 'Rua José Barros Magaldi', '300', 'casa 2',
        'Jardim São João', 'São Paulo', 'SP', FALSE, NULL, NOW())
ON CONFLICT (cpf) DO NOTHING;

INSERT INTO pet (cliente_id, nome, especie, raca_id, sexo, data_nascimento, castrado, ativo, criado_em)
SELECT c.id, 'Thor', 'CAO', r.id, 'MACHO', DATE '2021-03-10', TRUE, TRUE, NOW()
FROM cliente c, raca r
WHERE c.cpf = '12345678909' AND r.especie = 'CAO' AND r.nome = 'Labrador Retriever'
  AND NOT EXISTS (SELECT 1 FROM pet p WHERE p.cliente_id = c.id AND p.nome = 'Thor');

INSERT INTO pet (cliente_id, nome, especie, raca_id, sexo, data_nascimento, castrado, ativo, criado_em)
SELECT c.id, 'Mia', 'GATO', r.id, 'FEMEA', DATE '2023-08-02', FALSE, TRUE, NOW()
FROM cliente c, raca r
WHERE c.cpf = '12345678909' AND r.especie = 'GATO' AND r.nome = 'SRD (sem raça definida)'
  AND NOT EXISTS (SELECT 1 FROM pet p WHERE p.cliente_id = c.id AND p.nome = 'Mia');

INSERT INTO pet (cliente_id, nome, especie, raca_id, sexo, data_nascimento, castrado, ativo, criado_em)
SELECT c.id, 'Pipoca', 'CAO', r.id, 'FEMEA', DATE '2019-11-20', TRUE, TRUE, NOW()
FROM cliente c, raca r
WHERE c.cpf = '52998224725' AND r.especie = 'CAO' AND r.nome = 'Shih Tzu'
  AND NOT EXISTS (SELECT 1 FROM pet p WHERE p.cliente_id = c.id AND p.nome = 'Pipoca');
