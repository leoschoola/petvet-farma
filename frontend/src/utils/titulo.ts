const TITULOS: Record<string, string> = {
  entrar: 'Entrar', cadastro: 'Criar conta', 'meus-pets': 'Meus pets', clinica: 'Clínica', painel: 'Painel', retencao: 'Retenção',
  'area-entrega': 'Área de entrega', exames: 'Exames', 'minha-conta': 'Minha conta', clientes: 'Clientes', produtos: 'Produtos',
  carrinho: 'Carrinho', 'meus-pedidos': 'Meus pedidos', pedidos: 'Pedidos', estoque: 'Estoque', balcao: 'Balcão', caixa: 'Caixa',
  equipe: 'Equipe', privacidade: 'Privacidade',
};

/** Pelo primeiro pedaço do endereço, para o título nunca levar nome de cliente ou de pet ao histórico do navegador. */
export function tituloDaTela(caminho: string): string {
  const titulo = TITULOS[caminho.split('/')[1]];
  return titulo ? `${titulo} · PetVet Farma` : 'PetVet Farma';
}
