import { gtinValido } from './gtin';

describe('gtinValido', () => {
  it('aceita EAN-13 com dígito verificador certo', () => {
    expect(gtinValido('7891000000014')).toBe(true);
  });

  it('recusa quando o último dígito não confere', () => {
    expect(gtinValido('7891000000015')).toBe(false);
  });

  it('aceita EAN-8 e recusa tamanhos que não são GTIN', () => {
    expect(gtinValido('96385074')).toBe(true);
    expect(gtinValido('12345')).toBe(false);
    expect(gtinValido('78910000000a4')).toBe(false);
  });
});
