import { expect, test, type Page } from '@playwright/test';
import { entrar } from '../apoio/util';

/** Os rádios de escolha ficam escondidos dentro de rótulos-botão: clica-se no rótulo, como a pessoa faz. */
const escolher = (page: Page, grupo: string, opcao: string | RegExp) =>
  page.getByRole('group', { name: grupo }).locator('label', { hasText: opcao }).click();

/* Contra a API real a conta da Ana é uma só (crédito e avisos dela): os testes desta loja andam em fila. */
test.describe.configure({ mode: 'serial' });

async function porNoCarrinho(page: Page, busca: string, nome: string) {
  await page.goto('/produtos');
  await page.getByLabel('Buscar produto').fill(busca);
  await page.getByRole('button', { name: `Adicionar ${nome} ao carrinho` }).click();
}

/** Na API real a Ana pode ter crédito de execuções anteriores: desmarca para o teste pagar online. */
async function naoUsarCredito(page: Page) {
  const credito = page.getByLabel(/Usar meu crédito/);
  if (await credito.isVisible()) await credito.uncheck();
}

async function sair(page: Page) {
  await page.getByRole('button', { name: 'Sair' }).click();
  await expect(page.getByRole('link', { name: 'Entrar' })).toBeVisible();
}

test.describe('Loja online', () => {
  test('visitante monta o carrinho, entra, pede com entrega e acompanha até chegar', async ({ page }) => {
    await porNoCarrinho(page, 'Bifinho', 'Bifinho sabor carne 65 g');
    await page.getByRole('link', { name: 'Carrinho (1)', exact: true }).click();
    await page.getByLabel('Quantidade de Bifinho sabor carne 65 g').fill('2');
    await page.getByRole('link', { name: 'Entrar para finalizar' }).click();
    await page.getByLabel('Email').fill('ana@petvetfarma.dev');
    await page.getByLabel('Senha').fill('senha123');
    await page.getByRole('button', { name: 'Entrar', exact: true }).click();
    await expect(page).toHaveURL(/\/carrinho$/);

    await naoUsarCredito(page);
    const totais = page.getByLabel('Totais do pedido');
    await expect(totais).toContainText('R$ 17,80');
    await expect(totais).toContainText('R$ 5,00');
    await expect(totais).toContainText('R$ 22,80');
    await escolher(page, 'Pagamento (simulado)', 'Pix');
    await page.getByRole('button', { name: 'Fazer pedido' }).click();
    await expect(page.getByRole('status')).toContainText('Recebemos seu pedido');
    await expect(page.getByLabel('Andamento do pedido').locator('[aria-current="step"]')).toHaveText(/Pedido recebido/);
    const numero = (await page.getByRole('heading', { level: 1 }).innerText()).replace(/\D/g, '');

    // A equipe toca o pedido: separar, sair para entrega, entregue.
    await sair(page);
    await entrar(page, 'bruno@petvetfarma.dev');
    await page.getByRole('link', { name: 'Pedidos', exact: true }).click();
    await page.getByRole('list', { name: 'Entregas' }).getByRole('link', { name: new RegExp(`#${numero} `) }).click();
    for (const passo of ['separando', 'saiu para entrega', 'entregue']) {
      await page.getByRole('button', { name: `Marcar: ${passo}` }).click();
      await expect(page.getByLabel('Andamento do pedido').locator('[aria-current="step"]')).toHaveText(new RegExp(passo, 'i'));
    }

    // A cliente vê os avisos e o pedido entregue.
    await sair(page);
    await entrar(page, 'ana@petvetfarma.dev');
    await page.getByRole('link', { name: /Meus pedidos/ }).click();
    await expect(page.getByRole('list', { name: 'Avisos' })).toContainText(`Pedido #${numero} entregue. Obrigado!`);
    await expect(page.getByRole('list', { name: 'Meus pedidos' }).getByRole('link', { name: new RegExp(`#${numero} `) }))
      .toContainText('Entregue');
    await expect(page.getByRole('list', { name: 'Comprar de novo' })).toContainText('Bifinho sabor carne 65 g');
  });

  test('cliente reserva para retirar, paga o sinal de 20%, cancela e o sinal vira crédito', async ({ page }) => {
    await entrar(page, 'ana@petvetfarma.dev');
    await porNoCarrinho(page, 'Coleira', 'Coleira ajustável tamanho M');
    await page.goto('/carrinho');
    await escolher(page, 'Como você quer receber?', 'Retirar na loja');
    // O último dia da lista nunca é hoje (nem domingo): a reserva fica aberta até o cancelamento.
    await page.getByRole('group', { name: 'Dia da retirada' }).locator('label').last().click();
    await naoUsarCredito(page);
    const totais = page.getByLabel('Totais do pedido');
    await expect(totais).toContainText('R$ 29,90');
    await expect(totais.locator('div', { hasText: 'Sinal agora (20%)' })).toContainText('R$ 5,98');
    await page.getByRole('button', { name: 'Reservar' }).click();
    await expect(page.getByRole('status')).toContainText('Sua reserva está confirmada');
    await expect(page.getByLabel('Valores do pedido')).toContainText('R$ 23,92'); // restante a pagar na loja

    await page.getByRole('button', { name: 'Cancelar reserva' }).click();
    await page.getByRole('button', { name: 'Confirmar cancelamento' }).click();
    await expect(page.getByLabel('Andamento do pedido').locator('[aria-current="step"]')).toHaveText(/Cancelado/);
    await page.getByRole('link', { name: '← Meus pedidos' }).click();
    await expect(page.getByRole('heading', { name: /Crédito na loja/ })).toBeVisible();
    await expect(page.getByRole('list', { name: 'Extrato de crédito' })).toContainText('+ R$ 5,98 · sinal da reserva');
  });

  test('pagamento recusado não cria pedido e o carrinho continua lá', async ({ page }) => {
    await entrar(page, 'ana@petvetfarma.dev');
    await porNoCarrinho(page, 'granel Cães', 'Ração a granel Cães Adultos');
    await page.goto('/carrinho');
    await naoUsarCredito(page);
    await escolher(page, 'Pagamento (simulado)', 'Cartão');
    await page.getByLabel('Simular pagamento recusado').check();
    await page.getByRole('button', { name: 'Fazer pedido' }).click();
    await expect(page.getByRole('alert')).toHaveText(/pagamento recusado pela operadora \(simulação\)/i);
    await expect(page.getByRole('list', { name: 'Itens do carrinho' })).toContainText('Ração a granel Cães Adultos');
  });

  test('remédio com receita não vai para o carrinho', async ({ page }) => {
    await page.goto('/produtos');
    await page.getByLabel('Buscar produto').fill('Amoxicilina');
    await expect(page.getByText('Só no balcão, com a receita')).toBeVisible();
    await expect(page.getByRole('button', { name: /Adicionar Amoxicilina/ })).toHaveCount(0);
  });
});
