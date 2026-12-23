/**
 * Fotos do modo demonstração: guardadas como data URL no localStorage, uma chave por produto.
 * Separadas do "banco" do mock para o JSON principal não carregar imagens a cada gravação.
 */
const prefixo = 'petvet_mock_img_';

export function imagemMock(id: number): string | null {
  try {
    return localStorage.getItem(prefixo + id);
  } catch {
    return null;
  }
}

export function guardarImagemMock(id: number, dataUrl: string): boolean {
  try {
    localStorage.setItem(prefixo + id, dataUrl);
    return true;
  } catch {
    return false; // cota do localStorage estourou
  }
}

export function temImagemMock(id: number): boolean {
  return imagemMock(id) !== null;
}

export function limparImagensMock(): void {
  try {
    Object.keys(localStorage).filter((k) => k.startsWith(prefixo)).forEach((k) => localStorage.removeItem(k));
  } catch {
    // ignorado
  }
}
