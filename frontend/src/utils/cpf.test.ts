import { cpfValido } from './cpf';

describe('cpfValido', () => {
  it('aceita CPF válido com ou sem máscara', () => {
    expect(cpfValido('529.982.247-25')).toBe(true);
    expect(cpfValido('12345678909')).toBe(true);
  });

  it('recusa dígito verificador errado, tamanho errado e números repetidos', () => {
    expect(cpfValido('52998224724')).toBe(false);
    expect(cpfValido('1234567890')).toBe(false);
    expect(cpfValido('11111111111')).toBe(false);
  });
});
