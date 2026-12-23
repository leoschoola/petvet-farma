import { expect, test, type Page } from '@playwright/test';
import { entrar, sufixo } from '../apoio/util';

/** Os rádios de escolha ficam escondidos dentro de rótulos-botão: clica-se no rótulo, como a pessoa faz. */
const escolher = (page: Page, grupo: string, opcao: string | RegExp) =>
  page.getByRole('group', { name: grupo }).locator('label', { hasText: opcao }).click();

/*
 * O caixa é um só para a loja inteira: contra a API real, estes testes não podem rodar em paralelo
 * entre si (um fecharia o caixa do outro). No modo demonstração cada teste tem o seu navegador.
 */
test.describe.configure({ mode: 'serial' });

const esperadoNaGaveta = (page: Page) =>
  page.getByLabel('Resumo do caixa').locator('div', { hasText: 'Dinheiro esperado na gaveta' }).locator('dd');

/** Deixa um caixa novo aberto: se houver um aberto (de outro teste ou de ontem), fecha conferindo o valor esperado. */
async function abrirCaixaNovo(page: Page, fundo: string) {
  await page.goto('/caixa');
  const abrir = page.getByRole('form', { name: 'Abrir caixa' });
  const fechar = page.getByRole('form', { name: 'Fechar caixa' });
  await expect(abrir.or(fechar)).toBeVisible();
  if (await fechar.isVisible()) {
    const esperado = await esperadoNaGaveta(page).innerText();
    await fechar.getByLabel('Dinheiro contado na gaveta (R$)').fill(esperado.replace(/[^\d,]/g, ''));
    await fechar.getByRole('button', { name: 'Fechar caixa' }).click();
    await expect(page.getByRole('status')).toContainText('Caixa fechado');
  }
  await abrir.getByLabel('Fundo de troco (R$)').fill(fundo);
  await abrir.getByRole('button', { name: 'Abrir caixa' }).click();
  await expect(page.getByRole('form', { name: 'Fechar caixa' })).toBeVisible();
}

test.describe('Balcão e caixa', () => {
  test('funcionário abre o caixa, vende com troco e granel com desconto, faz sangria e fecha com diferença', async ({ page }) => {
    await entrar(page, 'bruno@petvetfarma.dev');
    await expect(page).toHaveURL(/\/balcao$/);
    await abrirCaixaNovo(page, '100');

    // Venda 1: 2 bifinhos no dinheiro, recebe R$ 20, troco R$ 2,20.
    await page.goto('/balcao');
    await page.getByLabel('Código de barras ou nome').fill('Bifinho');
    await page.getByRole('list', { name: 'Resultados da busca' }).getByRole('button', { name: /Bifinho sabor carne/ }).click();
    await page.getByRole('list', { name: 'Itens da venda' }).getByLabel('Qtd.').fill('2');
    await page.getByLabel('Valor recebido (R$)').fill('20');
    const totais = page.getByLabel('Totais');
    await expect(totais).toContainText('R$ 17,80');
    await expect(totais).toContainText('R$ 2,20');
    await page.getByRole('button', { name: 'Finalizar venda' }).click();
    const comprovante = page.getByRole('dialog', { name: 'Venda registrada' });
    await expect(comprovante).toContainText('R$ 2,20');
    await expect(comprovante).not.toContainText('Taxa da maquininha'); // taxa é só do dono
    await comprovante.getByRole('button', { name: 'Nova venda' }).click();

    // Venda 2: 350 g de granel no Pix com 10% de desconto. 8,72 − 0,87 = 7,85.
    await page.getByLabel('Código de barras ou nome').fill('granel Cães');
    await page.getByRole('list', { name: 'Resultados da busca' }).getByRole('button', { name: /granel Cães/ }).click();
    await page.getByRole('list', { name: 'Itens da venda' }).getByLabel('Peso (kg)').fill('0,350');
    await escolher(page, 'Pagamento', 'Pix');
    await page.getByRole('group', { name: 'Tipo de desconto' }).getByRole('button', { name: '%' }).click();
    await page.getByLabel('Valor do desconto').fill('15');
    await expect(page.getByText('Acima de 10% só com o dono.')).toBeVisible();
    await page.getByLabel('Valor do desconto').fill('10');
    await expect(totais).toContainText('R$ 7,85');
    await page.getByRole('button', { name: 'Finalizar venda' }).click();
    await expect(page.getByRole('dialog', { name: 'Venda registrada' })).toContainText('R$ 7,85');
    await page.getByRole('dialog', { name: 'Venda registrada' }).getByRole('button', { name: 'Nova venda' }).click();

    // Caixa: só o dinheiro entra na gaveta (100 + 17,80). Sangria de 50 deixa 67,80.
    await page.goto('/caixa');
    await expect(esperadoNaGaveta(page)).toHaveText('R$ 117,80');
    await expect(page.getByLabel('Resumo do caixa')).not.toContainText('Líquido do dia');
    await escolher(page, 'Movimento de dinheiro', /Sangria/);
    await page.getByLabel('Valor (R$)').fill('50');
    await page.getByLabel('Motivo').fill('depósito no banco');
    await page.getByRole('button', { name: 'Registrar' }).click();
    await expect(esperadoNaGaveta(page)).toHaveText('R$ 67,80');
    await expect(page.getByRole('list', { name: 'Vendas do caixa' }).getByRole('listitem')).toHaveCount(2);

    // Fechamento: contou 67,00. Falta 0,80 e o sistema exige explicação.
    const fechar = page.getByRole('form', { name: 'Fechar caixa' });
    await fechar.getByLabel('Dinheiro contado na gaveta (R$)').fill('67');
    await expect(fechar.getByText(/Diferença de -R\$ 0,80/)).toBeVisible();
    await fechar.getByRole('button', { name: 'Fechar caixa' }).click();
    await expect(fechar.getByRole('alert')).toContainText(/explique a diferença/i);
    await fechar.getByLabel('Justificativa').fill('troco dado a mais');
    await fechar.getByRole('button', { name: 'Fechar caixa' }).click();
    await expect(page.getByRole('status')).toContainText('Diferença de -R$ 0,80');
    await expect(page.getByRole('form', { name: 'Abrir caixa' })).toBeVisible();
  });

  test('dono vende no crédito parcelado, vê a taxa da maquininha e edita as taxas', async ({ page }) => {
    await entrar(page, 'dono@petvetfarma.dev');
    await abrirCaixaNovo(page, '0');

    // Leitor de código de barras: digita o código e dá Enter.
    await page.goto('/balcao');
    await page.getByLabel('Código de barras ou nome').fill('7891000000021');
    await page.getByLabel('Código de barras ou nome').press('Enter');
    await expect(page.getByRole('list', { name: 'Itens da venda' })).toContainText('Bifinho sabor carne');
    await escolher(page, 'Pagamento', 'Crédito');
    await page.getByLabel('Parcelas').selectOption('3');
    await page.getByRole('button', { name: 'Finalizar venda' }).click();
    const comprovante = page.getByRole('dialog', { name: 'Venda registrada' });
    await expect(comprovante).toContainText('Crédito em 3x');
    await expect(comprovante).toContainText('Taxa da maquininha');
    await comprovante.getByRole('button', { name: 'Nova venda' }).click();

    await page.goto('/caixa');
    await expect(page.getByLabel('Resumo do caixa')).toContainText('Líquido do dia');
    const taxas = page.getByRole('form', { name: 'Taxas de cartão' });
    await taxas.getByLabel('Débito (%)').fill('2,05');
    await taxas.getByRole('button', { name: 'Salvar taxas' }).click();
    await expect(taxas.getByRole('status')).toHaveText('Taxas salvas.');
    await taxas.getByLabel('Débito (%)').fill('1,99');
    await taxas.getByRole('button', { name: 'Salvar taxas' }).click();
    await expect(taxas.getByRole('status')).toHaveText('Taxas salvas.');

    // Sem dinheiro na gaveta: fecha com 0 e sem diferença.
    const fechar = page.getByRole('form', { name: 'Fechar caixa' });
    await fechar.getByLabel('Dinheiro contado na gaveta (R$)').fill('0');
    await fechar.getByRole('button', { name: 'Fechar caixa' }).click();
    await expect(page.getByRole('status').first()).toContainText('O dinheiro bateu com o esperado.');
  });

  test('veterinária não entra no balcão nem no caixa', async ({ page }) => {
    await entrar(page, 'paula@petvetfarma.dev');
    await page.goto('/balcao');
    await expect(page.getByRole('heading', { name: 'Balcão', level: 1 })).toHaveCount(0);
    await page.goto('/caixa');
    await expect(page.getByRole('heading', { name: 'Caixa', level: 1 })).toHaveCount(0);
  });
});

test.describe('Retirada de reserva no balcão', () => {
  test('cliente reserva, funcionário registra a retirada no Pix e o pedido fecha', async ({ page }) => {
    await entrar(page, 'ana@petvetfarma.dev');
    await page.goto('/produtos');
    await page.getByLabel('Buscar produto').fill('Areia');
    await page.getByRole('button', { name: 'Adicionar Areia higiênica 4 kg ao carrinho' }).click();
    await page.goto('/carrinho');
    await escolher(page, 'Como você quer receber?', 'Retirar na loja');
    await page.getByRole('group', { name: 'Dia da retirada' }).locator('label').first().click();
    const credito = page.getByLabel(/Usar meu crédito/);
    if (await credito.isVisible()) await credito.uncheck();
    await page.getByRole('button', { name: 'Reservar' }).click();
    await expect(page.getByRole('status')).toContainText('Sua reserva está confirmada');
    const numero = (await page.getByRole('heading', { level: 1 }).innerText()).replace(/\D/g, '');
    await page.getByRole('button', { name: 'Sair' }).click();

    await entrar(page, 'bruno@petvetfarma.dev');
    await abrirCaixaNovo(page, '50');
    await page.goto(`/pedidos/${numero}`);
    await expect(page.getByLabel('Valores do pedido')).toContainText('R$ 18,32'); // 22,90 − sinal de 4,58
    await escolher(page, 'Cliente retirou: como pagou o restante?', 'Pix');
    await page.getByRole('button', { name: 'Registrar retirada' }).click();
    await expect(page.getByLabel('Andamento do pedido').locator('[aria-current="step"]')).toHaveText(/Retirado/);
    await page.goto('/caixa');
    await expect(page.getByLabel('Resumo do caixa')).toContainText('R$ 18,32');
  });
});

test.describe('Receita da veterinária no balcão', () => {
  test('controlado só sai com a receita do sistema, e a receita some depois da venda', async ({ page }) => {
    const notificacao = `MAPA-${sufixo()}`;
    await entrar(page, 'paula@petvetfarma.dev');
    await page.goto('/clinica');
    await page.getByLabel('Buscar paciente').fill('Mia');
    await page.getByRole('list', { name: 'Pacientes' }).getByRole('link', { name: /^Mia/ }).click();
    await page.getByRole('button', { name: 'Abrir atendimento' }).click();
    await page.getByLabel('A: avaliação').fill('Dor pós-operatória.');
    await page.getByLabel('P: plano').fill('Analgésico por 3 dias.');
    await page.getByLabel('Próximos passos').fill('Rever em 3 dias.');
    await page.getByLabel('Adicionar produto').fill('Tramadol');
    await page.getByRole('list', { name: 'Produtos encontrados' }).getByRole('button', { name: /Tramadol/ }).click();
    await page.getByLabel('Como usar').fill('1 comprimido a cada 12 horas');
    await page.getByRole('button', { name: 'Salvar rascunho' }).click();
    await expect(page.getByRole('alert')).toContainText(/informe o número da notificação/i);
    await page.getByLabel('Número da notificação (MAPA)').fill(notificacao);
    await page.getByRole('button', { name: 'Assinar', exact: true }).click();
    await page.getByRole('button', { name: 'Assinar agora' }).click();
    await expect(page.getByRole('status')).toContainText('Assinado por');
    await page.getByRole('button', { name: 'Sair' }).click();

    await entrar(page, 'bruno@petvetfarma.dev');
    await abrirCaixaNovo(page, '50');
    await page.goto('/balcao');
    // Sem receita, o servidor recusa.
    await page.getByLabel('Código de barras ou nome').fill('7891000000090');
    await page.getByLabel('Código de barras ou nome').press('Enter');
    await expect(page.getByRole('list', { name: 'Itens da venda' })).toContainText('Controlado');
    await escolher(page, 'Pagamento', 'Pix');
    await page.getByRole('button', { name: 'Finalizar venda' }).click();
    await expect(page.getByRole('alert')).toContainText(/só sai com a receita da veterinária/i);

    const escolherAna = async () => {
      await page.getByLabel('Cliente (opcional)').fill('Ana Souza');
      await page.getByRole('list', { name: 'Clientes encontrados' }).getByRole('button', { name: /Ana Souza/ }).click();
    };
    await escolherAna();
    const receitas = page.getByRole('region', { name: 'Receitas da veterinária' });
    const usarReceita = () => receitas.getByRole('listitem').filter({ hasText: notificacao }).getByRole('button').click();
    await usarReceita();
    await expect(page.getByRole('alert').filter({ hasText: /tire a linha/i })).toBeVisible();
    await page.getByRole('list', { name: 'Itens da venda' }).getByRole('button', { name: /Tirar|Remover/ }).click();
    await usarReceita();
    await expect(page.getByRole('list', { name: 'Itens da venda' })).toContainText('Receita de Dra. Paula Reis para Mia');
    await page.getByRole('button', { name: 'Finalizar venda' }).click();
    await page.getByRole('dialog', { name: 'Venda registrada' }).getByRole('button', { name: 'Nova venda' }).click();

    await escolherAna();
    await expect(receitas).toContainText('Amoxicilina'); // a do atendimento da demonstração continua lá
    await expect(receitas).not.toContainText(notificacao);
  });
});
