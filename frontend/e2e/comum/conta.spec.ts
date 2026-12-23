import { expect, test, type Page } from '@playwright/test';
import { cpfAleatorio, entrar, simularViaCep, sufixo } from '../apoio/util';

async function criarConta(page: Page) {
  await simularViaCep(page);
  const email = `conta${sufixo()}@exemplo.com`;
  await page.goto('/cadastro');
  await page.getByLabel('Nome completo').fill('Conta Teste');
  await page.getByLabel('CPF').fill(cpfAleatorio());
  await page.getByLabel('Celular (WhatsApp)').fill('11912345678');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Senha').fill('senha-forte-1');
  await page.getByLabel('CEP').fill('05815000');
  await expect(page.getByLabel('Rua')).toHaveValue('Rua José Barros Magaldi');
  await page.getByLabel('Número').fill('20');
  await page.getByRole('button', { name: 'Criar conta' }).click();
  await expect(page).toHaveURL(/\/meus-pets$/);
  return email;
}

test('cliente troca a senha, continua na conta e entra com a nova', async ({ page }) => {
  const email = await criarConta(page);
  await page.getByRole('link', { name: 'Minha conta' }).click();
  await page.getByLabel('Senha atual').fill('senha-forte-1');
  await page.getByLabel('Nova senha').fill('senha-forte-2');
  await page.getByRole('button', { name: 'Trocar senha' }).click();
  await expect(page.getByRole('status')).toHaveText('Senha trocada.');

  await page.reload();
  await expect(page.getByRole('heading', { name: 'Minha conta', level: 1 })).toBeVisible();
  await page.getByRole('button', { name: 'Sair' }).click();
  await entrar(page, email, 'senha-forte-2');
});

test('cliente exclui a conta com a senha e não entra mais', async ({ page }) => {
  const email = await criarConta(page);
  await page.getByRole('link', { name: 'Minha conta' }).click();
  await page.getByRole('button', { name: 'Excluir minha conta' }).click();
  const janela = page.getByRole('dialog', { name: 'Excluir minha conta' });
  await janela.getByLabel('Digite a sua senha para confirmar').fill('errada-errada');
  await janela.getByRole('button', { name: 'Excluir de vez' }).click();
  await expect(janela.getByRole('alert')).toHaveText(/senha incorreta/i);
  await janela.getByLabel('Digite a sua senha para confirmar').fill('senha-forte-1');
  await janela.getByRole('button', { name: 'Excluir de vez' }).click();
  await expect(page.getByRole('link', { name: 'Entrar' })).toBeVisible();

  await page.goto('/entrar');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Senha').fill('senha-forte-1');
  await page.getByRole('button', { name: 'Entrar', exact: true }).click();
  await expect(page.getByRole('alert')).toHaveText(/email ou senha inválidos/i);
});

test('equipe troca só a senha; privacidade abre sem login', async ({ page }) => {
  await page.goto('/');
  await page.getByRole('link', { name: 'Privacidade' }).click();
  await expect(page.getByRole('heading', { name: 'Privacidade', level: 1 })).toBeVisible();
  await expect(page).toHaveTitle('Privacidade · PetVet Farma');

  await entrar(page, 'paula@petvetfarma.dev');
  await page.getByRole('link', { name: 'Minha conta' }).click();
  await expect(page.getByRole('button', { name: 'Trocar senha' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Excluir minha conta' })).toHaveCount(0);
});
