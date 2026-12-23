import { expect, test } from '@playwright/test';
import { cpfAleatorio, entrar, simularViaCep, sufixo } from '../apoio/util';

test.describe('Login e perfis', () => {
  test('senha errada mostra a mensagem da API', async ({ page }) => {
    await page.goto('/entrar');
    // Email que não existe: na API real, errar a senha de uma conta demo 5 vezes a bloquearia.
    await page.getByLabel('Email').fill(`ninguem${sufixo()}@exemplo.com`);
    await page.getByLabel('Senha').fill('senha-errada');
    await page.getByRole('button', { name: 'Entrar', exact: true }).click();
    await expect(page.getByRole('alert')).toHaveText(/email ou senha inválidos/i);
  });

  test('cada perfil cai na sua tela inicial', async ({ page }) => {
    await entrar(page, 'dono@petvetfarma.dev');
    await expect(page).toHaveURL(/\/painel$/);
    await expect(page.getByRole('heading', { name: 'Painel', level: 1 })).toBeVisible();
    await page.getByRole('button', { name: 'Sair' }).click();

    await entrar(page, 'bruno@petvetfarma.dev');
    await expect(page).toHaveURL(/\/balcao$/);
    await page.getByRole('button', { name: 'Sair' }).click();

    await entrar(page, 'ana@petvetfarma.dev');
    await expect(page).toHaveURL(/\/meus-pets$/);
  });

  test('tela de outro perfil manda de volta: cliente não abre a equipe, anônimo vai para o login', async ({ page }) => {
    await page.goto('/clientes');
    await expect(page).toHaveURL(/\/entrar$/);

    await entrar(page, 'ana@petvetfarma.dev');
    await page.goto('/equipe');
    await expect(page.getByRole('heading', { name: 'Equipe', level: 1 })).toHaveCount(0);
    await expect(page).toHaveURL(/\/$/);
  });
});

test.describe('Cliente', () => {
  test('cria a conta com CPF e CEP e cadastra um gato com raça', async ({ page }) => {
    await simularViaCep(page);
    const id = sufixo();
    await page.goto('/cadastro');
    await page.getByLabel('Nome completo').fill('Joana Teste');
    await page.getByLabel('CPF').fill(cpfAleatorio());
    await page.getByLabel('Celular (WhatsApp)').fill('11912345678');
    await page.getByLabel('Email').fill(`joana${id}@exemplo.com`);
    await page.getByLabel('Senha').fill('senha-forte-1');
    await page.getByLabel('CEP').fill('05815000');
    await expect(page.getByLabel('Rua')).toHaveValue('Rua José Barros Magaldi');
    await page.getByLabel('Número').fill('20');
    await page.getByRole('button', { name: 'Criar conta' }).click();

    await expect(page).toHaveURL(/\/meus-pets$/);
    await page.getByRole('button', { name: 'Cadastrar pet' }).click();
    await page.getByLabel('Nome do pet').fill('Frajola');
    await page.getByText('Gato', { exact: true }).click();
    await page.getByRole('button', { name: /Escolher raça/ }).click();
    await page.getByLabel('Buscar raça').fill('siam');
    await page.getByRole('button', { name: 'Siamês' }).click();
    await page.getByText('Fêmea', { exact: true }).click();
    await page.getByLabel('Data de nascimento').fill('2023-05-10');
    await page.getByRole('button', { name: 'Salvar pet' }).click();

    const pets = page.getByRole('list', { name: 'Pets' });
    await expect(pets.getByText('Frajola')).toBeVisible();
    await expect(pets.getByText(/Gato · Siamês · fêmea/)).toBeVisible();
  });

  test('CPF inválido é barrado antes de enviar', async ({ page }) => {
    await page.goto('/cadastro');
    await page.getByLabel('CPF').fill('11111111111');
    await page.getByLabel('CPF').blur();
    await expect(page.getByText(/cpf inválido/i)).toBeVisible();
  });
});

test.describe('Balcão e equipe', () => {
  test('funcionário acha cliente pelo começo do CPF e vê os pets dele', async ({ page }) => {
    await entrar(page, 'bruno@petvetfarma.dev');
    await page.goto('/clientes');
    await page.getByLabel('Buscar por CPF ou nome').fill('529');
    await page.getByRole('link', { name: /Carlos Lima/ }).click();
    await expect(page.getByRole('heading', { name: 'Carlos Lima', level: 1 })).toBeVisible();
    await expect(page.getByRole('list', { name: 'Pets' }).getByText('Pipoca')).toBeVisible();
  });

  test('dono cadastra veterinário (CRMV obrigatório) e o desativa', async ({ page }) => {
    await entrar(page, 'dono@petvetfarma.dev');
    const id = sufixo();
    const nome = `Dr. Teste ${id}`;
    await page.getByRole('link', { name: 'Equipe', exact: true }).click();
    await page.getByLabel('Nome').fill(nome);
    await page.getByLabel('Email').fill(`vet${id}@exemplo.com`);
    await page.getByLabel('Senha inicial').fill('senha-forte-1');
    await page.getByText('Veterinária', { exact: true }).click();
    await page.getByLabel('CRMV').fill('CRMV-SP 12345');
    await page.getByRole('button', { name: 'Cadastrar', exact: true }).click();

    const equipe = page.getByRole('list', { name: 'Equipe' });
    await expect(equipe.getByText(nome)).toBeVisible();
    await page.getByRole('button', { name: `Desativar ${nome}` }).click();
    await expect(page.getByRole('button', { name: `Ativar ${nome}` })).toBeVisible();
  });
});
