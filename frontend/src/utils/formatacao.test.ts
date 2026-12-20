import { formatarCep, formatarMoeda, lerDecimal, formatarPreco, formatarQuantidade, formatarTelefone, paraUnidadeBase } from './formatacao';

describe('formatarTelefone', () => {
  it('formata fixo com DDD', () => {
    expect(formatarTelefone('1158510836')).toBe('(11) 5851-0836');
  });

  it('formata celular com 9 dígitos', () => {
    expect(formatarTelefone('11912345678')).toBe('(11) 91234-5678');
  });

  it('devolve o valor original quando o tamanho não é de telefone', () => {
    expect(formatarTelefone('123')).toBe('123');
  });
});

describe('formatarCep', () => {
  it('coloca o hífen', () => {
    expect(formatarCep('05815000')).toBe('05815-000');
  });
});

describe('formatações da Fase 1', () => {
  it('formata CPF aos poucos, enquanto a pessoa digita', async () => {
    const { formatarCpf } = await import('./formatacao');
    expect(formatarCpf('123')).toBe('123');
    expect(formatarCpf('1234567')).toBe('123.456.7');
    expect(formatarCpf('12345678909')).toBe('123.456.789-09');
  });

  it('máscaras de telefone e CEP', async () => {
    const { mascararTelefone, mascararCep } = await import('./formatacao');
    expect(mascararTelefone('11912345678')).toBe('(11) 91234-5678');
    expect(mascararTelefone('1158510836')).toBe('(11) 5851-0836');
    expect(mascararCep('05815000')).toBe('05815-000');
  });

  it('idade e data sem erro de fuso', async () => {
    const { idade, formatarData } = await import('./formatacao');
    const hoje = new Date(2026, 11, 20);
    expect(idade('2026-12-01', hoje)).toBe('menos de 1 mês');
    expect(idade('2026-06-20', hoje)).toBe('6 meses');
    expect(idade('2023-12-21', hoje)).toBe('2 anos');
    expect(formatarData('2024-03-01')).toBe('01/03/2024');
  });
});

describe('dinheiro e quantidades da Fase 2', () => {
  it('lê decimal com vírgula ou ponto', () => {
    expect(lerDecimal('12,50')).toBe(12.5);
    expect(lerDecimal('12.50')).toBe(12.5);
    expect(lerDecimal('1.234,56')).toBe(1234.56);
    expect(Number.isNaN(lerDecimal(''))).toBe(true);
  });

  it('formata moeda e preço por kg no granel', () => {
    expect(formatarMoeda(8.72)).toBe('R$ 8,72');
    expect(formatarPreco(24.9, 'GRANEL')).toBe('R$ 24,90/kg');
    expect(formatarPreco(24.9, 'UNIDADE')).toBe('R$ 24,90');
  });

  it('mostra granel em g ou kg e unidade em un.', () => {
    expect(formatarQuantidade(350, 'GRANEL')).toBe('350 g');
    expect(formatarQuantidade(32000, 'GRANEL')).toBe('32 kg');
    expect(formatarQuantidade(2500, 'GRANEL')).toBe('2,5 kg');
    expect(formatarQuantidade(3, 'UNIDADE')).toBe('3 un.');
  });

  it('converte o digitado para a unidade base (granel em gramas)', () => {
    expect(paraUnidadeBase('1,5', 'GRANEL')).toBe(1500);
    expect(paraUnidadeBase('0,35', 'GRANEL')).toBe(350);
    expect(paraUnidadeBase('4', 'UNIDADE')).toBe(4);
    expect(paraUnidadeBase('1,5', 'UNIDADE')).toBeNull();
    expect(paraUnidadeBase('0', 'GRANEL')).toBeNull();
    expect(paraUnidadeBase('abc', 'UNIDADE')).toBeNull();
    // Teclado de celular com ponto: "1.5" é 1,5 kg, não 15 kg.
    expect(paraUnidadeBase('1.5', 'GRANEL')).toBe(1500);
    expect(paraUnidadeBase('1.250,5', 'GRANEL')).toBe(1250500);
  });
});
