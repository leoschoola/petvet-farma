import { formatarCep, formatarTelefone } from './formatacao';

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
