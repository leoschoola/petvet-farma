/** Mesma regra do back-end (Documentos.gtinValido): pesos 3 e 1 da direita para a esquerda. */
export function gtinValido(codigo: string): boolean {
  if (!/^\d{8}$|^\d{12,14}$/.test(codigo)) return false;
  let soma = 0;
  for (let i = codigo.length - 2, peso = 3; i >= 0; i--, peso = 4 - peso) soma += Number(codigo[i]) * peso;
  return (10 - (soma % 10)) % 10 === Number(codigo[codigo.length - 1]);
}
