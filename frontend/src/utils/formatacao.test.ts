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
