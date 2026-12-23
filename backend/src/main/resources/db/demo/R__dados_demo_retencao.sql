-- Movimento de demonstração para o painel e a retenção: só no profile dev. Pessoas e números fictícios.
-- Vendas dos últimos 40 dias, mais uma visita antiga de cada cliente sumido (longe de 30, 60 e 90 dias, para o
-- robô não escrever antes de o dono testar o botão). Datas relativas ao dia da carga.

INSERT INTO cliente (usuario_id, nome, cpf, telefone, email, cep, logradouro, numero, complemento, bairro, cidade, uf,
                     consentimento_whatsapp, consentimento_em, criado_em)
SELECT NULL, v.nome, v.cpf, v.telefone, NULL, '05815000', 'Rua José Barros Magaldi', v.numero, NULL, 'Jardim São João',
       'São Paulo', 'SP', v.aceita, CASE WHEN v.aceita THEN NOW() - INTERVAL '120 days' END, NOW() - INTERVAL '120 days'
FROM (VALUES
    ('Marina Costa', '70000000159', '11900000003', '41', TRUE),
    ('Rafael Dias', '70000000230', '11900000004', '77', TRUE),
    ('João Pedro Alves', '70000000310', '11900000005', '215', FALSE)
) AS v(nome, cpf, telefone, numero, aceita)
ON CONFLICT (cpf) DO NOTHING;

DO $$
DECLARE
    v_bruno BIGINT; v_dono BIGINT; v_dia INT; v_n INT; v_i INT; v_quando TIMESTAMP;
    v_caixa BIGINT; v_venda BIGINT; v_lote BIGINT; v_dinheiro NUMERIC(12,2); v_cliente BIGINT;
    v_produto RECORD; v_itens INT; v_total NUMERIC(12,2); v_forma TEXT; v_taxa NUMERIC(5,2);
BEGIN
    IF EXISTS (SELECT 1 FROM lote WHERE codigo = 'DEMO-HIST') THEN
        RETURN; -- já carregado
    END IF;
    SELECT id INTO v_bruno FROM usuario WHERE email = 'bruno@petvetfarma.dev';
    SELECT id INTO v_dono FROM usuario WHERE email = 'dono@petvetfarma.dev';

    -- O que será vendido no histórico, com o custo de compra. A coleira fica sem custo, de propósito.
    CREATE TEMP TABLE demo_item ON COMMIT DROP AS
    SELECT v.ordem, p.id, p.preco, p.tipo_venda, v.qtd::bigint AS qtd, v.custo::numeric(12,2) AS custo
    FROM (VALUES
        (0, 'Ração Premium Cães Adultos 15 kg', 1, 142.00),
        (1, 'Ração a granel Cães Adultos', 3000, 15.50),
        (2, 'Bifinho sabor carne 65 g', 4, 4.20),
        (3, 'Areia higiênica 4 kg', 2, 14.30),
        (4, 'Antipulgas comprimido cães 10 a 20 kg', 1, 61.00),
        (5, 'Coleira ajustável tamanho M', 1, NULL)
    ) AS v(ordem, nome, qtd, custo) JOIN produto p ON p.nome = v.nome;

    -- Banco já em uso pode ter renomeado algum produto da demo: usa os que achar.
    SELECT COUNT(*) INTO v_itens FROM demo_item;
    IF v_itens = 0 THEN
        RETURN;
    END IF;

    INSERT INTO lote (produto_id, codigo, validade, quantidade_atual, criado_em)
    SELECT id, 'DEMO-HIST', CASE WHEN ordem = 4 THEN CURRENT_DATE + 300 END, 0, NOW() - INTERVAL '101 days' FROM demo_item;

    FOR v_dia IN REVERSE 100..1 LOOP
        IF v_dia > 40 AND v_dia NOT IN (45, 75, 100) THEN CONTINUE; END IF;
        IF v_dia <= 40 AND EXTRACT(DOW FROM CURRENT_DATE - v_dia) = 0 THEN CONTINUE; END IF; -- domingo
        v_quando := CURRENT_DATE - v_dia + TIME '09:00';
        INSERT INTO caixa (status, aberto_por, aberto_em, valor_abertura, fechado_por, fechado_em, valor_esperado, valor_contado, diferenca)
        VALUES ('FECHADO', v_bruno, v_quando, 100, v_bruno, v_quando + INTERVAL '10 hours', 100, 100, 0) RETURNING id INTO v_caixa;
        v_dinheiro := 0;
        v_n := CASE WHEN v_dia > 40 THEN 1 ELSE 2 + (v_dia * 7) % 4 END;
        FOR v_i IN 1..v_n LOOP
            SELECT * INTO v_produto FROM demo_item ORDER BY ordem LIMIT 1 OFFSET (v_dia * 5 + v_i * 7) % v_itens;
            v_total := ROUND(v_produto.preco * v_produto.qtd / CASE WHEN v_produto.tipo_venda = 'GRANEL' THEN 1000 ELSE 1 END, 2);
            v_forma := (ARRAY['PIX', 'DINHEIRO', 'DEBITO', 'CREDITO'])[1 + (v_dia + v_i) % 4];
            v_taxa := CASE v_forma WHEN 'DEBITO' THEN 1.99 WHEN 'CREDITO' THEN 3.49 ELSE 0 END;
            v_cliente := NULL;
            IF v_i = 1 AND v_dia IN (45, 75, 100) THEN
                SELECT id INTO v_cliente FROM cliente
                WHERE cpf = CASE v_dia WHEN 45 THEN '70000000159' WHEN 75 THEN '70000000230' ELSE '70000000310' END;
            END IF;
            INSERT INTO venda (caixa_id, cliente_id, vendedor_id, criado_em, subtotal, desconto, total, forma_pagamento, parcelas,
                               valor_recebido, troco, taxa_percentual, taxa_valor)
            VALUES (v_caixa, v_cliente, v_bruno, v_quando + v_i * INTERVAL '100 minutes', v_total, 0, v_total, v_forma, 1,
                    CASE WHEN v_forma = 'DINHEIRO' THEN v_total END, CASE WHEN v_forma = 'DINHEIRO' THEN 0 END,
                    v_taxa, ROUND(v_total * v_taxa / 100, 2)) RETURNING id INTO v_venda;
            INSERT INTO venda_item (venda_id, produto_id, quantidade, preco_unitario, total, receita_conferida)
            VALUES (v_venda, v_produto.id, v_produto.qtd, v_produto.preco, v_total, FALSE);
            SELECT id INTO v_lote FROM lote WHERE produto_id = v_produto.id AND codigo = 'DEMO-HIST';
            -- O que saiu também entrou: saldo do lote termina em zero e o livro-razão fecha.
            INSERT INTO movimentacao_estoque (produto_id, lote_id, tipo, quantidade, custo_unitario, motivo, usuario_id, criado_em)
            VALUES (v_produto.id, v_lote, 'ENTRADA', v_produto.qtd, v_produto.custo, 'compra (demo)', v_dono, v_quando);
            INSERT INTO movimentacao_estoque (produto_id, lote_id, tipo, quantidade, motivo, usuario_id, criado_em, venda_id)
            VALUES (v_produto.id, v_lote, 'VENDA', -v_produto.qtd, 'venda #' || v_venda, v_bruno,
                    v_quando + v_i * INTERVAL '100 minutes', v_venda);
            IF v_forma = 'DINHEIRO' THEN v_dinheiro := v_dinheiro + v_total; END IF;
        END LOOP;
        UPDATE caixa SET valor_esperado = 100 + v_dinheiro, valor_contado = 100 + v_dinheiro WHERE id = v_caixa;
    END LOOP;
END $$;
