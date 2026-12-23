import { expect, test } from '@playwright/test';
import { entrar, sufixo } from '../apoio/util';

const daquiA = (dias: number) => {
  const d = new Date();
  d.setDate(d.getDate() + dias);
  return d.toLocaleDateString('sv-SE');
};

test.describe('Catálogo público', () => {
  test('visitante vê a vitrine, filtra por categoria e vê o preço por kg do granel', async ({ page }) => {
    await page.goto('/produtos');
    await expect(page.getByRole('heading', { name: 'Produtos', level: 1 })).toBeVisible();
    await page.getByRole('group', { name: 'Categorias' }).getByRole('button', { name: 'Ração' }).click();
    const vitrine = page.getByRole('list', { name: 'Produtos' });
    await expect(vitrine.getByText('Ração a granel Cães Adultos')).toBeVisible();
    await expect(vitrine.getByText('R$ 24,90/kg')).toBeVisible();
    await expect(vitrine.getByText('Bifinho sabor carne 65 g')).toHaveCount(0);
  });
});

test.describe('Estoque', () => {
  test('funcionário cadastra produto com validade, dá duas entradas e a baixa sai do lote que vence antes (FEFO)', async ({ page }) => {
    const id = sufixo();
    const nome = `Vermífugo teste ${id}`;
    await entrar(page, 'bruno@petvetfarma.dev');
    await page.goto('/estoque');
    await page.getByRole('link', { name: 'Novo produto' }).click();

    await page.getByLabel('Nome').fill(nome);
    await page.getByLabel('Preço (R$)').fill('31,50');
    await page.getByLabel('Categoria').selectOption({ label: 'Antipulgas e vermífugos' });
    await page.getByLabel('Controla lote e validade').check();
    await page.getByRole('button', { name: 'Salvar produto' }).click();
    await expect(page.getByRole('heading', { name: nome, level: 1 })).toBeVisible();

    const entrada = async (lote: string, validade: string, qtd: string) => {
      await page.getByRole('button', { name: 'Entrada', exact: true }).click();
      const dialogo = page.getByRole('dialog', { name: 'Entrada no estoque' });
      await dialogo.getByLabel('Quantidade').fill(qtd);
      await dialogo.getByLabel('Lote').fill(lote);
      await dialogo.getByLabel('Validade').fill(validade);
      await dialogo.getByRole('button', { name: 'Registrar entrada' }).click();
      await expect(page.getByRole('status')).toHaveText('Entrada registrada.');
    };
    await entrada(`L${id}A`, daquiA(300), '5');
    await entrada(`L${id}B`, daquiA(30), '3');
    await expect(page.getByLabel('Saldo')).toContainText('8 un.');

    await page.getByRole('button', { name: 'Baixa', exact: true }).click();
    const baixa = page.getByRole('dialog', { name: 'Baixa no estoque' });
    await baixa.getByLabel('Quantidade').fill('4');
    await baixa.getByLabel('Motivo').fill('embalagem danificada');
    await baixa.getByRole('button', { name: 'Registrar baixa' }).click();
    await expect(page.getByRole('status')).toHaveText('Baixa registrada.');

    // O lote B (vence antes) zerou e saiu da lista; sobrou 4 do lote A.
    const lotes = page.getByRole('list', { name: 'Lotes' });
    await expect(lotes.getByText(`L${id}B`)).toHaveCount(0);
    await expect(lotes.getByRole('listitem')).toHaveCount(1);
    await expect(lotes).toContainText('4 un.');
    await expect(page.getByLabel('Saldo')).toContainText('4 un.');
  });

  test('baixa maior que o saldo mostra a mensagem da API e não muda nada', async ({ page }) => {
    await entrar(page, 'bruno@petvetfarma.dev');
    await page.goto('/estoque');
    await page.getByLabel('Buscar no estoque').fill('Coleira ajustável');
    await page.getByRole('link', { name: /Coleira ajustável/ }).first().click();
    const saldoAntes = await page.getByLabel('Saldo').innerText();
    await page.getByRole('button', { name: 'Baixa', exact: true }).click();
    const baixa = page.getByRole('dialog', { name: 'Baixa no estoque' });
    await baixa.getByLabel('Quantidade').fill('99999');
    await baixa.getByLabel('Motivo').fill('teste');
    await baixa.getByRole('button', { name: 'Registrar baixa' }).click();
    await expect(baixa.getByRole('alert')).toHaveText(/estoque insuficiente: há \d+/i);
    await baixa.getByRole('button', { name: 'Fechar' }).click();
    await expect(page.getByLabel('Saldo')).toHaveText(saldoAntes);
  });

  test('veterinária vê estoque e alertas de validade, mas não movimenta', async ({ page }) => {
    await entrar(page, 'paula@petvetfarma.dev');
    await page.goto('/estoque');
    await expect(page.getByRole('heading', { name: /Validade nos próximos 30 dias/ })).toBeVisible();
    await expect(page.getByText(/venceu há \d+ dias?/).first()).toBeVisible();
    await expect(page.getByRole('link', { name: 'Novo produto' })).toHaveCount(0);
    await page.getByRole('list', { name: 'Produtos em estoque' }).getByRole('link').first().click();
    await expect(page.getByLabel('Saldo')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Entrada', exact: true })).toHaveCount(0);
  });

  test('cliente não abre o estoque', async ({ page }) => {
    await entrar(page, 'ana@petvetfarma.dev');
    await page.goto('/estoque');
    await expect(page).toHaveURL(/\/$/);
  });
});
