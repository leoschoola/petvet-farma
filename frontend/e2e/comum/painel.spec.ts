import { expect, test } from '@playwright/test';
import { cpfAleatorio, entrar, simularViaCep, sufixo } from '../apoio/util';

test.describe('Painel e retenção', () => {
  test('dono abre o painel, troca o período e vai resolver o estoque', async ({ page }) => {
    await entrar(page, 'dono@petvetfarma.dev');
    await expect(page).toHaveURL(/\/painel$/);
    await expect(page.getByText('Faturamento', { exact: true }).first()).toBeVisible();
    await expect(page.getByRole('table', { name: 'Mais vendidos' }).getByRole('row')).toHaveCount(6);

    await page.getByRole('button', { name: '7 dias' }).click();
    await expect(page.getByRole('button', { name: '7 dias' })).toHaveAttribute('aria-pressed', 'true');
    await page.getByText('Ver os números').click();
    await expect(page.getByRole('table', { name: 'Faturamento por dia' }).locator('tbody tr')).toHaveCount(7);

    await page.getByRole('list', { name: 'Agora na loja' }).getByRole('link', { name: /para repor/ }).click();
    await expect(page).toHaveURL(/\/estoque$/);
  });

  test('dono filtra os sumidos e manda a mensagem uma vez só', async ({ page }) => {
    await entrar(page, 'dono@petvetfarma.dev');
    await page.getByRole('link', { name: 'Retenção', exact: true }).click();
    const sumidos = page.getByRole('list', { name: 'Clientes sumidos' });
    await expect(sumidos.getByText('Marina Costa')).toBeVisible();

    await page.getByRole('button', { name: '60 dias' }).click();
    await expect(sumidos.getByText('Marina Costa')).toHaveCount(0);
    const rafael = sumidos.getByRole('listitem').filter({ hasText: 'Rafael Dias' });
    await expect(rafael.getByRole('link', { name: /WhatsApp/ })).toHaveAttribute('href', /^https:\/\/wa\.me\/5511900000004\?text=Oi/);
    await rafael.getByRole('button', { name: /Enviar mensagem/ }).click();

    await expect(rafael.getByText('já avisado')).toBeVisible();
    await expect(rafael.getByRole('button')).toHaveCount(0);
    await expect(page.getByRole('list', { name: 'Mensagens' }).getByText('Rafael Dias').first()).toBeVisible();
    // Sem consentimento (LGPD), não há botão de enviar.
    const joao = sumidos.getByRole('listitem').filter({ hasText: 'João Pedro Alves' });
    await expect(joao.getByText('não aceita mensagens')).toBeVisible();
    await expect(joao.getByRole('button')).toHaveCount(0);
  });

  test('dono inclui uma área e o cliente de lá passa a receber em casa', async ({ page }) => {
    await simularViaCep(page);
    const prefixo = String(10000 + Math.floor(Math.random() * 80000));
    await entrar(page, 'dono@petvetfarma.dev');
    await page.getByRole('link', { name: 'Onde a loja entrega' }).click();
    await page.getByLabel('Começo do CEP').fill(prefixo);
    await page.getByLabel('Região').fill('Bairro novo');
    await page.getByRole('button', { name: 'Salvar área' }).click();
    const areas = page.getByRole('list', { name: 'Áreas de entrega' });
    await expect(areas.getByText(prefixo)).toBeVisible();
    await page.getByRole('button', { name: 'Sair' }).click();

    await page.goto('/cadastro');
    await page.getByLabel('Nome completo').fill('Cliente Longe');
    await page.getByLabel('CPF').fill(cpfAleatorio());
    await page.getByLabel('Celular (WhatsApp)').fill('11912345678');
    await page.getByLabel('Email').fill(`longe${sufixo()}@exemplo.com`);
    await page.getByLabel('Senha').fill('senha-forte-1');
    await page.getByLabel('CEP').fill(`${prefixo}000`);
    // Na demo este CEP não é conhecido: a pessoa preenche à mão.
    await page.getByLabel('Rua').fill('Rua Nova');
    await page.getByLabel('Número').fill('20');
    await page.getByLabel('Bairro').fill('Bairro novo');
    await page.getByLabel('Cidade').fill('São Paulo');
    await page.getByLabel('UF').fill('SP');
    await page.getByRole('button', { name: 'Criar conta' }).click();
    await expect(page).toHaveURL(/\/meus-pets$/);
    await page.goto('/produtos');
    await page.getByRole('button', { name: 'Adicionar Bifinho sabor carne 65 g ao carrinho' }).click();
    await page.goto('/carrinho');
    await expect(page.getByText(/Entregamos em .*Bairro novo/)).toBeVisible();
  });
});
