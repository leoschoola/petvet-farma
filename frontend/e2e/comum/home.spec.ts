import { expect, test } from '@playwright/test';

test.describe('Página inicial', () => {
  test('mostra localização, horário e redes sociais da loja', async ({ page }) => {
    await page.goto('/');

    await expect(page.getByRole('heading', { level: 1, name: 'PetVet Farma' })).toBeVisible();
    await expect(page.getByText(/Rua José Barros Magaldi, 15/)).toBeVisible();
    await expect(page.getByText('Segunda a sábado, das 9h às 19h')).toBeVisible();
    await expect(page.getByRole('link', { name: 'Como chegar' })).toHaveAttribute('href', /google\.com\/maps/);
    await expect(page.getByRole('link', { name: 'WhatsApp' })).toHaveAttribute('href', 'https://wa.me/551158510836');
    await expect(page.getByRole('link', { name: 'Instagram' })).toHaveAttribute(
      'href',
      'https://www.instagram.com/petvetfarma/',
    );
  });

  test('o logo do cabeçalho volta ao início a partir de qualquer página', async ({ page }) => {
    await page.goto('/pagina-que-nao-existe');
    await expect(page.getByRole('heading', { name: 'Página não encontrada' })).toBeVisible();

    await page.getByRole('link', { name: 'PetVet Farma, voltar ao início' }).click();

    await expect(page).toHaveURL(/\/$/);
    await expect(page.getByText('Segunda a sábado, das 9h às 19h')).toBeVisible();
  });
});
