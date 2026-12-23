-- Clínica de demonstração: só no profile dev. Pacientes, parceiros e números fictícios.
-- O Flyway roda as repetíveis em ordem alfabética: este arquivo vem depois de "dados_demo" e "dados_demo_catalogo".

INSERT INTO produto (nome, descricao, categoria_id, codigo_barras, especie, tipo_venda, preco, exige_receita, controlado,
                     controla_validade, estoque_minimo, ativo, criado_em)
SELECT 'Tramadol veterinário 12 mg', 'Analgésico controlado. Só com a receita da veterinária no sistema.', c.id,
       '7891000000090', NULL, 'UNIDADE', 38.00, TRUE, TRUE, TRUE, 2, TRUE, NOW()
FROM categoria c
WHERE c.nome = 'Medicamentos' AND NOT EXISTS (SELECT 1 FROM produto p WHERE p.nome = 'Tramadol veterinário 12 mg');

INSERT INTO lote (produto_id, codigo, validade, quantidade_atual, criado_em)
SELECT p.id, 'TR501', CURRENT_DATE + 300, 6, NOW() FROM produto p WHERE p.nome = 'Tramadol veterinário 12 mg'
ON CONFLICT (produto_id, codigo) DO NOTHING;

INSERT INTO movimentacao_estoque (produto_id, lote_id, tipo, quantidade, custo_unitario, motivo, usuario_id, criado_em)
SELECT l.produto_id, l.id, 'ENTRADA', l.quantidade_atual, NULL, 'carga inicial (demo)', u.id, NOW()
FROM lote l JOIN usuario u ON u.email = 'dono@petvetfarma.dev'
WHERE l.codigo = 'TR501' AND NOT EXISTS (SELECT 1 FROM movimentacao_estoque m WHERE m.lote_id = l.id);

INSERT INTO parceiro_exame (nome, telefone, ativo, criado_em) VALUES
    ('Imagem Vet Sul', '11900000011', TRUE, NOW()),
    ('Raio-X Pet Móvel', '11900000012', TRUE, NOW())
ON CONFLICT (nome) DO NOTHING;

INSERT INTO ficha_clinica (pet_id, alergias, problemas_ativos, uso_continuo, pendencias, atualizado_por, atualizado_em)
SELECT p.id, 'Dipirona (vômito)', 'Displasia de quadril leve', 'Condroitina 1x ao dia', 'Repetir raio-X do quadril', u.id, NOW()
FROM pet p JOIN cliente c ON c.id = p.cliente_id JOIN usuario u ON u.email = 'paula@petvetfarma.dev'
WHERE c.cpf = '12345678909' AND p.nome = 'Thor'
ON CONFLICT (pet_id) DO NOTHING;

INSERT INTO vacina_aplicada (pet_id, tipo, grupo, aplicada_em, proxima_dose, lote, na_loja, registrado_por, registrado_em)
SELECT p.id, v.tipo, v.grupo, v.aplicada, v.proxima, v.lote, TRUE, u.id, NOW()
FROM (VALUES
    ('Thor', 'V10', 'POLIVALENTE_CANINA', CURRENT_DATE - 350, CURRENT_DATE + 15, 'V10-88'),
    ('Thor', 'ANTIRRABICA', 'ANTIRRABICA', CURRENT_DATE - 375, CURRENT_DATE - 10, 'AR-31'),
    ('Mia', 'V4', 'POLIVALENTE_FELINA', CURRENT_DATE - 100, CURRENT_DATE + 265, 'V4-07')
) AS v(pet, tipo, grupo, aplicada, proxima, lote)
JOIN pet p ON p.nome = v.pet
JOIN cliente c ON c.id = p.cliente_id AND c.cpf = '12345678909'
JOIN usuario u ON u.email = 'paula@petvetfarma.dev'
WHERE NOT EXISTS (SELECT 1 FROM vacina_aplicada a WHERE a.pet_id = p.id AND a.tipo = v.tipo);

-- Um atendimento assinado do Thor. Nasce rascunho, recebe a receita e só então é assinado:
-- os triggers não deixam pôr receita em prontuário já assinado, nem na carga da demo.
DO $$
DECLARE
    v_pet BIGINT;
    v_vet BIGINT;
    v_atendimento BIGINT;
BEGIN
    SELECT p.id INTO v_pet FROM pet p JOIN cliente c ON c.id = p.cliente_id WHERE c.cpf = '12345678909' AND p.nome = 'Thor';
    SELECT id INTO v_vet FROM usuario WHERE email = 'paula@petvetfarma.dev';
    IF v_pet IS NULL OR EXISTS (SELECT 1 FROM atendimento WHERE pet_id = v_pet) THEN
        RETURN;
    END IF;
    INSERT INTO atendimento (pet_id, veterinario_id, tipo, status, queixa, subjetivo, objetivo, peso_kg, temperatura,
                             avaliacao, plano, proximos_passos, iniciado_em, atualizado_em)
    VALUES (v_pet, v_vet, 'CONSULTA', 'RASCUNHO', 'Mancando da pata traseira', 'Tutora relata que manca depois do passeio há 4 dias.',
            'Dor leve à extensão do quadril direito. Demais parâmetros normais.', 31.40, 38.6,
            'Crise de dor por displasia de quadril leve.', 'Repouso por 10 dias e antibiótico para a ferida da pata.',
            'Reavaliar em 15 dias; se ainda mancar, pedir raio-X.', NOW() - INTERVAL '3 days', NOW() - INTERVAL '3 days')
    RETURNING id INTO v_atendimento;
    INSERT INTO prescricao_item (atendimento_id, produto_id, produto_nome, quantidade, posologia)
    SELECT v_atendimento, id, nome, 1, '1 comprimido a cada 12 horas por 7 dias' FROM produto WHERE nome = 'Amoxicilina veterinária 250 mg';
    UPDATE atendimento SET status = 'ASSINADO', assinado_em = iniciado_em + INTERVAL '35 minutes',
                           crmv_assinatura = 'CRMV-SP 00000', versao = 1,
                           paciente_nome = 'Thor', paciente_descricao = 'cão, Labrador Retriever', tutor_nome = 'Ana Souza'
    WHERE id = v_atendimento;
END $$;
