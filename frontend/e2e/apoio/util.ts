import { expect, type Page } from '@playwright/test';

export const SENHA_DEMO = 'senha123';

/** Gera um CPF válido diferente a cada chamada: a API real guarda os dados entre execuções. */
export function cpfAleatorio(): string {
  const base = Array.from({ length: 9 }, () => Math.floor(Math.random() * 10));
  if (base.every((d) => d === base[0])) base[0] = (base[0] + 1) % 10;
  const digito = (nums: number[]) => {
    const soma = nums.reduce((acc, n, i) => acc + n * (nums.length + 1 - i), 0);
    const resto = soma % 11;
    return resto < 2 ? 0 : 11 - resto;
  };
  const d1 = digito(base);
  const d2 = digito([...base, d1]);
  return [...base, d1, d2].join('');
}

export const sufixo = () => `${Date.now()}${Math.floor(Math.random() * 1000)}`;

/** O ViaCEP é externo: nos testes ele é simulado, para o resultado não depender da internet. */
export async function simularViaCep(page: Page) {
  await page.route('https://viacep.com.br/**', (rota) =>
    rota.fulfill({
      json: { cep: '05815-000', logradouro: 'Rua José Barros Magaldi', bairro: 'Jardim São João', localidade: 'São Paulo', uf: 'SP' },
    }),
  );
}

export async function entrar(page: Page, email: string, senha = SENHA_DEMO) {
  await page.goto('/entrar');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Senha').fill(senha);
  await page.getByRole('button', { name: 'Entrar', exact: true }).click();
  await expect(page.getByRole('button', { name: 'Sair' })).toBeVisible();
}
