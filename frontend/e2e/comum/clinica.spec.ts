import { readFile } from 'node:fs/promises';
import { expect, test, type Page } from '@playwright/test';
import { entrar, sufixo } from '../apoio/util';

const sair = (page: Page) => page.getByRole('button', { name: 'Sair' }).click();

async function abrirFicha(page: Page, pet: string) {
  await page.goto('/clinica');
  await page.getByLabel('Buscar paciente').fill(pet);
  await page.getByRole('list', { name: 'Pacientes' }).getByRole('link', { name: new RegExp(`^${pet}`) }).click();
  await expect(page.getByRole('heading', { level: 1, name: pet })).toBeVisible();
}

async function abrirAtendimento(page: Page, pet: string, tipo: string) {
  await abrirFicha(page, pet);
  await page.getByLabel('Novo atendimento').selectOption({ label: tipo });
  await page.getByRole('button', { name: 'Abrir atendimento' }).click();
  await expect(page.getByRole('heading', { level: 1, name: `${tipo}: ${pet}` })).toBeVisible();
}

async function preencherSoap(page: Page, queixa: string) {
  await page.getByLabel('Queixa principal').fill(queixa);
  await page.getByLabel('Peso (kg)').fill('4,2');
  await page.getByLabel('A: avaliação').fill('Dermatite leve.');
  await page.getByLabel('P: plano').fill('Banho terapêutico.');
  await page.getByLabel('Próximos passos').fill('Rever em 10 dias.');
}

async function assinar(page: Page) {
  await page.getByRole('button', { name: 'Assinar', exact: true }).click();
  await page.getByRole('button', { name: 'Assinar agora' }).click();
}

async function baixarPdf(page: Page, clicar: () => Promise<void>, nome: RegExp) {
  const espera = page.waitForEvent('download');
  await clicar();
  const arquivo = await espera;
  expect(arquivo.suggestedFilename()).toMatch(nome);
  expect((await readFile(await arquivo.path())).subarray(0, 5).toString()).toBe('%PDF-');
}

test.describe('Clínica', () => {
  test('veterinária escreve, salva, assina e acrescenta adendo; a tutora baixa o prontuário', async ({ page }) => {
    const queixa = `Coceira ${sufixo()}`;
    await entrar(page, 'paula@petvetfarma.dev');
    await expect(page).toHaveURL(/\/clinica$/);
    await abrirAtendimento(page, 'Mia', 'Consulta');

    // Sem avaliação não assina: a mensagem vem da API.
    await page.getByLabel('Queixa principal').fill(queixa);
    await assinar(page);
    await expect(page.getByRole('alert')).toContainText(/preencha a avaliação e o plano/i);

    await preencherSoap(page, queixa);
    await page.getByRole('button', { name: 'Salvar rascunho' }).click();
    await expect(page.getByRole('status')).toHaveText('Rascunho salvo.');

    // Mudou depois de salvar: o aviso some e sair pede confirmação.
    await page.getByLabel('Temperatura (°C)').fill('39');
    await expect(page.getByRole('status')).toHaveCount(0);
    page.once('dialog', (d) => d.dismiss());
    await page.getByRole('link', { name: '← Ficha de Mia' }).click();
    await expect(page.getByLabel('Temperatura (°C)')).toHaveValue('39');
    await page.getByRole('button', { name: 'Salvar rascunho' }).click();
    await expect(page.getByRole('status')).toHaveText('Rascunho salvo.');
    await page.reload();
    await expect(page.getByLabel('Queixa principal')).toHaveValue(queixa);
    await expect(page.getByLabel('Peso (kg)')).toHaveValue('4,2');

    await assinar(page);
    await expect(page.getByRole('status')).toContainText('Assinado por Dra. Paula Reis (CRMV-SP 00000)');
    await expect(page.getByLabel('Queixa principal')).toHaveCount(0);
    await page.getByLabel('Acrescentar um adendo').fill('Tutora ligou: melhorou.');
    await page.getByRole('button', { name: 'Registrar adendo' }).click();
    await expect(page.getByRole('article', { name: 'Prontuário' })).toContainText('Tutora ligou: melhorou.');
    await baixarPdf(page, () => page.getByRole('button', { name: /Declaração de comparecimento/ }).click(), /^declaracao-\d+\.pdf$/);
    await sair(page);

    await entrar(page, 'ana@petvetfarma.dev');
    await page.getByRole('link', { name: 'Vacinas e consultas de Mia' }).click();
    await expect(page.getByRole('list', { name: 'Vacinas' })).toContainText('V4 (felina)');
    const consulta = page.getByRole('list', { name: 'Consultas' }).getByRole('listitem').filter({ hasText: queixa });
    await baixarPdf(page, () => consulta.getByRole('button', { name: 'Prontuário (PDF)' }).click(), /^prontuario-\d+\.pdf$/);
  });

  test('duas abas no mesmo rascunho: a segunda é avisada e não apaga a primeira', async ({ page, context }) => {
    test.skip(test.info().project.name !== 'api', 'na demonstração cada aba tem o seu próprio banco');
    await entrar(page, 'paula@petvetfarma.dev');
    await abrirAtendimento(page, 'Pipoca', 'Retorno');
    const outra = await context.newPage();
    await outra.goto(page.url());
    await expect(outra.getByLabel('Queixa principal')).toBeVisible();

    await page.getByLabel('Queixa principal').fill('escrito na primeira aba');
    await page.getByRole('button', { name: 'Salvar rascunho' }).click();
    await expect(page.getByRole('status')).toHaveText('Rascunho salvo.');

    await outra.getByLabel('Queixa principal').fill('escrito na segunda aba');
    await outra.getByRole('button', { name: 'Salvar rascunho' }).click();
    await expect(outra.getByRole('alert')).toContainText(/mudou em outra tela/i);
    await outra.getByRole('button', { name: 'Recarregar o rascunho' }).click();
    await expect(outra.getByLabel('Queixa principal')).toHaveValue('escrito na primeira aba');
  });

  test('cirurgia só é assinada depois do termo', async ({ page }) => {
    const procedimento = `Castração ${sufixo()}`;
    await entrar(page, 'paula@petvetfarma.dev');
    await abrirAtendimento(page, 'Pipoca', 'Cirurgia');
    await preencherSoap(page, 'Castração eletiva');
    await assinar(page);
    await expect(page.getByRole('alert')).toContainText(/só com o termo de consentimento assinado/i);

    // Registra sem sair da tela: o que já foi escrito continua lá.
    await page.getByLabel('S: o que o tutor conta').fill('Escrito antes do termo.');
    await page.getByRole('button', { name: 'Registrar termo' }).click();
    const termo = page.getByRole('dialog', { name: 'Novo termo' });
    await termo.getByLabel('Procedimento').fill(procedimento);
    await baixarPdf(page, () => termo.getByRole('button', { name: /termo em branco/ }).click(), /^termo-em-branco\.pdf$/);
    await termo.getByLabel('Riscos explicados ao tutor').fill('Risco anestésico e sangramento.');
    await termo.getByRole('button', { name: 'Registrar termo' }).click();
    await expect(page.getByLabel('Termo assinado pelo tutor').locator('option:checked')).toHaveText(`${procedimento}, assinado por Carlos Lima`);
    await expect(page.getByLabel('S: o que o tutor conta')).toHaveValue('Escrito antes do termo.');
    await assinar(page);
    await expect(page.getByRole('status')).toContainText('Assinado por');
  });

  test('exame pedido pela veterinária é conferido pelo dono e entra na margem', async ({ page }) => {
    const parceiro = `Imagem ${sufixo()}`;
    await entrar(page, 'dono@petvetfarma.dev');
    await page.goto('/exames');
    await page.getByLabel('Nome do parceiro').fill(parceiro);
    await page.getByRole('button', { name: 'Cadastrar parceiro' }).click();
    await expect(page.getByRole('list', { name: 'Parceiros' })).toContainText(parceiro);
    await sair(page);

    await entrar(page, 'paula@petvetfarma.dev');
    await abrirAtendimento(page, 'Thor', 'Consulta');
    await expect(page.getByLabel('Alertas do paciente')).toContainText('Dipirona');
    await preencherSoap(page, 'Dor abdominal');
    await page.getByRole('button', { name: 'Pedir exame' }).click();
    await page.getByLabel('Exame', { exact: true }).selectOption({ label: 'Ultrassom abdominal (R$ 180,00)' });
    await page.getByLabel('Parceiro').selectOption({ label: parceiro });
    await assinar(page);
    await expect(page.getByRole('status')).toContainText('Assinado por');
    await sair(page);

    await entrar(page, 'dono@petvetfarma.dev');
    await page.goto('/exames');
    const pedido = page.getByRole('form', { name: 'Conferir Ultrassom abdominal de Thor' })
      .filter({ has: page.locator('option:checked', { hasText: parceiro }) });
    await pedido.getByLabel('Custo (R$)').fill('120,50');
    await expect(pedido).toContainText('Margem: R$ 59,50');
    await pedido.getByRole('button', { name: 'Conferir' }).click();
    await expect(page.getByRole('table', { name: 'Margem por parceiro' }).getByRole('row', { name: new RegExp(parceiro) })).toContainText('R$ 59,50');
  });

  test('vacina registrada aparece na ficha com a próxima dose; balcão não abre a clínica', async ({ page }) => {
    const lote = `L${sufixo()}`;
    await entrar(page, 'paula@petvetfarma.dev');
    await abrirFicha(page, 'Pipoca');
    await page.getByRole('button', { name: 'Registrar vacina' }).click();
    const form = page.getByRole('form', { name: 'Registrar vacina' });
    await expect(form.getByLabel('Vacina', { exact: true })).not.toContainText('felina');
    await form.getByLabel('Vacina', { exact: true }).selectOption({ label: 'Giárdia' });
    await form.getByLabel('Lote (opcional)').fill(lote);
    await form.getByRole('button', { name: 'Registrar vacina' }).click();
    await expect(page.getByRole('list', { name: 'Vacinas' }).getByRole('listitem').filter({ hasText: lote })).toContainText('Próxima em');

    // Registrou errado: anula com motivo, e o registro fica marcado.
    const registro = page.getByRole('list', { name: 'Vacinas' }).getByRole('listitem').filter({ hasText: lote });
    await registro.getByRole('button', { name: /^Anular/ }).click();
    const anular = page.getByRole('form', { name: 'Anular vacina' });
    await anular.getByLabel('O que está errado').fill('Era outro pet');
    await anular.getByRole('button', { name: 'Anular registro' }).click();
    await expect(registro).toContainText('Anulada: Era outro pet');
    await expect(registro).not.toContainText('Próxima em');
    await sair(page);

    await entrar(page, 'bruno@petvetfarma.dev');
    await page.goto('/clinica');
    await expect(page.getByRole('heading', { name: 'Clínica', level: 1 })).toHaveCount(0);
  });
});
