import { expect, test } from '@playwright/test';

test('no celular a página não tem rolagem horizontal e os botões têm área de toque de 44px', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByText(/Rua José Barros Magaldi/)).toBeVisible();

  const larguras = await page.evaluate(() => ({
    conteudo: document.documentElement.scrollWidth,
    tela: window.innerWidth,
  }));
  expect(larguras.conteudo).toBeLessThanOrEqual(larguras.tela);

  for (const nome of ['Como chegar', 'WhatsApp', 'Instagram']) {
    const caixa = await page.getByRole('link', { name: nome }).boundingBox();
    expect(caixa?.height ?? 0).toBeGreaterThanOrEqual(44);
  }
});
