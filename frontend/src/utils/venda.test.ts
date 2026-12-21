import { calcularVenda, descontoCentavos, passaDoLimite, totalDoItemCentavos } from './venda';

describe('contas da venda (iguais às do CalculoVenda da API)', () => {
  it('granel: preço por kg × gramas, arredondando meio centavo para cima', () => {
    expect(totalDoItemCentavos(24.9, 350, 'GRANEL')).toBe(872); // 8,715 → 8,72
    expect(totalDoItemCentavos(8.9, 3, 'UNIDADE')).toBe(2670);
  });

  it('não erra centavo como o float do JavaScript', () => {
    // 0,1 + 0,2 em float dá 0,30000000000000004; em centavos dá 30.
    const r = calcularVenda([10, 20], null, null, 'PIX', null, 0);
    expect(r.total).toBe(30);
  });

  it('desconto em % e em R$', () => {
    expect(descontoCentavos(10000, 'PERCENTUAL', 10)).toBe(1000);
    expect(descontoCentavos(10000, 'VALOR', 5.5)).toBe(550);
    expect(descontoCentavos(10000, null, null)).toBe(0);
  });

  it('troco no dinheiro', () => {
    const r = calcularVenda([4350], null, null, 'DINHEIRO', 50, 0);
    expect(r.troco).toBe(650);
  });

  it('recusa recebido menor que o total, com a mesma mensagem da API', () => {
    expect(() => calcularVenda([4350], null, null, 'DINHEIRO', 40, 0)).toThrow('valor recebido menor que o total de R$ 43,50');
  });

  it('recusa desconto igual ao subtotal e valor recebido fora do dinheiro', () => {
    expect(() => calcularVenda([1000], 'VALOR', 10, 'PIX', null, 0)).toThrow('o desconto não pode ser igual ou maior que o subtotal');
    expect(() => calcularVenda([1000], null, null, 'PIX', 20, 0)).toThrow('valor recebido é só para pagamento em dinheiro');
  });

  it('taxa da maquininha sobre o total', () => {
    expect(calcularVenda([10000], null, null, 'CREDITO', null, 3.49).taxa).toBe(349);
  });

  it('limite de 10% de desconto do funcionário', () => {
    expect(passaDoLimite(10000, 1000)).toBe(false);
    expect(passaDoLimite(10000, 1001)).toBe(true);
    // 10% de R$ 12,35 = 1,235 → 1,24: quem digita 10% não é barrado pelo arredondamento.
    expect(passaDoLimite(1235, descontoCentavos(1235, 'PERCENTUAL', 10))).toBe(false);
  });
});
