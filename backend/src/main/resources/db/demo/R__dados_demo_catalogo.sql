-- Catálogo e estoque de demonstração: só no profile dev. Marcas fictícias.
-- Repetível: cada INSERT é idempotente (ON CONFLICT / NOT EXISTS), para não duplicar se rodar de novo.
-- Validades relativas a hoje, para sempre haver algo "vencendo" na demo.

INSERT INTO produto (nome, descricao, categoria_id, codigo_barras, especie, tipo_venda, preco, exige_receita,
                     controla_validade, estoque_minimo, ativo, criado_em)
SELECT v.nome, v.descricao, c.id, v.codigo, v.especie, v.tipo, v.preco, v.receita, v.validade, v.minimo, TRUE, NOW()
FROM (VALUES
    ('Ração Premium Cães Adultos 15 kg', 'Frango e arroz, sem corantes.', 'Ração', '7891000000014', 'CAO', 'UNIDADE', 189.90, FALSE, FALSE, 3),
    ('Ração a granel Cães Adultos', 'Vendida por peso. Preço por quilo.', 'Ração', NULL, 'CAO', 'GRANEL', 24.90, FALSE, FALSE, 5000),
    ('Ração a granel Gatos Castrados', 'Vendida por peso. Preço por quilo.', 'Ração', NULL, 'GATO', 'GRANEL', 32.00, FALSE, FALSE, 3000),
    ('Bifinho sabor carne 65 g', NULL, 'Petiscos', '7891000000021', 'CAO', 'UNIDADE', 8.90, FALSE, FALSE, 10),
    ('Antipulgas comprimido cães 10 a 20 kg', 'Proteção por 30 dias.', 'Antipulgas e vermífugos', '7891000000038', 'CAO', 'UNIDADE', 89.90, FALSE, TRUE, 4),
    ('Vermífugo gatos 2 comprimidos', NULL, 'Antipulgas e vermífugos', '7891000000045', 'GATO', 'UNIDADE', 34.50, FALSE, TRUE, 4),
    ('Amoxicilina veterinária 250 mg', 'Antibiótico. Venda com receita.', 'Medicamentos', '7891000000052', NULL, 'UNIDADE', 46.00, TRUE, TRUE, 2),
    ('Coleira ajustável tamanho M', NULL, 'Acessórios', '7891000000069', NULL, 'UNIDADE', 29.90, FALSE, FALSE, 2),
    ('Areia higiênica 4 kg', NULL, 'Higiene', '7891000000076', 'GATO', 'UNIDADE', 22.90, FALSE, FALSE, 6),
    ('Bolinha com guizo', NULL, 'Brinquedos', '7891000000083', 'GATO', 'UNIDADE', 9.90, FALSE, FALSE, 5)
) AS v(nome, descricao, categoria, codigo, especie, tipo, preco, receita, validade, minimo)
JOIN categoria c ON c.nome = v.categoria
WHERE NOT EXISTS (SELECT 1 FROM produto p WHERE p.nome = v.nome);

-- Lotes já com o saldo da carga inicial. A movimentação logo abaixo é a "origem" de cada saldo.
INSERT INTO lote (produto_id, codigo, validade, quantidade_atual, criado_em)
SELECT p.id, v.codigo, v.validade, v.qtd, NOW()
FROM (VALUES
    ('Ração Premium Cães Adultos 15 kg', 'SEM-LOTE', NULL::date, 8),
    ('Ração a granel Cães Adultos', 'SEM-LOTE', NULL::date, 32000),
    ('Ração a granel Gatos Castrados', 'SEM-LOTE', NULL::date, 2500),
    ('Bifinho sabor carne 65 g', 'SEM-LOTE', NULL::date, 40),
    ('Antipulgas comprimido cães 10 a 20 kg', 'AP2301', CURRENT_DATE + 20, 3),
    ('Antipulgas comprimido cães 10 a 20 kg', 'AP2405', CURRENT_DATE + 240, 10),
    ('Vermífugo gatos 2 comprimidos', 'VG118', CURRENT_DATE - 5, 2),
    ('Vermífugo gatos 2 comprimidos', 'VG131', CURRENT_DATE + 400, 6),
    ('Amoxicilina veterinária 250 mg', 'AMX77', CURRENT_DATE + 90, 5),
    ('Coleira ajustável tamanho M', 'SEM-LOTE', NULL::date, 7),
    ('Areia higiênica 4 kg', 'SEM-LOTE', NULL::date, 4)
) AS v(produto, codigo, validade, qtd)
JOIN produto p ON p.nome = v.produto
ON CONFLICT (produto_id, codigo) DO NOTHING;

INSERT INTO movimentacao_estoque (produto_id, lote_id, tipo, quantidade, custo_unitario, motivo, usuario_id, criado_em)
SELECT l.produto_id, l.id, 'ENTRADA', l.quantidade_atual, NULL, 'carga inicial (demo)', u.id, NOW()
FROM lote l
JOIN usuario u ON u.email = 'dono@petvetfarma.dev'
WHERE l.quantidade_atual > 0
  AND NOT EXISTS (SELECT 1 FROM movimentacao_estoque m WHERE m.lote_id = l.id);
