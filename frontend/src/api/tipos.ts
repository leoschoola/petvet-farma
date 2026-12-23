/** Espelho dos DTOs do back-end (pacote dto/). Mudou lá, muda aqui e no mock. */

export type Perfil = 'DONO' | 'FUNCIONARIO' | 'VETERINARIO' | 'CLIENTE';
export type Especie = 'CAO' | 'GATO';
export type Sexo = 'MACHO' | 'FEMEA';

export interface Usuario {
  id: number;
  nome: string;
  email: string;
  perfil: Perfil;
  crmv: string | null;
  ativo: boolean;
  clienteId: number | null;
}

export interface LoginResposta {
  token: string;
  usuario: Usuario;
}

export interface Endereco {
  cep: string;
  logradouro: string;
  numero: string;
  complemento?: string | null;
  bairro: string;
  cidade: string;
  uf: string;
}

export interface Cliente {
  id: number;
  nome: string;
  cpf: string;
  telefone: string;
  email: string | null;
  endereco: Endereco;
  consentimentoWhatsapp: boolean;
  consentimentoEm: string | null;
  temConta: boolean;
}

export interface ClienteResumo {
  id: number;
  nome: string;
  cpf: string;
  telefone: string;
}

export interface Raca {
  id: number;
  especie: Especie;
  nome: string;
}

export interface Pet {
  id: number;
  clienteId: number;
  nome: string;
  especie: Especie;
  raca: Raca;
  sexo: Sexo;
  dataNascimento: string;
  castrado: boolean;
}

export interface PetPedido {
  nome: string;
  racaId: number;
  sexo: Sexo;
  dataNascimento: string;
  castrado: boolean;
}

export interface ClientePedido {
  nome: string;
  telefone: string;
  email?: string;
  endereco: Endereco;
  consentimentoWhatsapp: boolean;
}

export const NOME_PERFIL: Record<Perfil, string> = {
  DONO: 'Dono',
  FUNCIONARIO: 'Funcionário',
  VETERINARIO: 'Veterinária',
  CLIENTE: 'Cliente',
};

// ---------- Fase 2: catálogo e estoque ----------

/** UNIDADE: quantidade em unidades. GRANEL: quantidade em gramas e preço por kg. */
export type TipoVenda = 'UNIDADE' | 'GRANEL';
export type TipoMovimentacao = 'ENTRADA' | 'AJUSTE_POSITIVO' | 'AJUSTE_NEGATIVO' | 'PERDA' | 'VENDA' | 'PEDIDO' | 'DEVOLUCAO_PEDIDO';

export interface Categoria {
  id: number;
  nome: string;
}

export interface Produto {
  id: number;
  nome: string;
  descricao: string | null;
  categoria: Categoria;
  codigoBarras: string | null;
  especie: Especie | null;
  tipoVenda: TipoVenda;
  /** Por unidade, ou por kg no granel. Vem como número do JSON (BigDecimal na API). */
  preco: number;
  exigeReceita: boolean;
  controlaValidade: boolean;
  /** Controlado: só sai com a receita da veterinária registrada no sistema. */
  controlado: boolean;
  /** Dado interno: só vem para a equipe (null no catálogo público). */
  estoqueMinimo: number | null;
  ativo: boolean;
  temImagem: boolean;
  disponivel: boolean;
}

export interface ProdutoPedido {
  nome: string;
  descricao: string | null;
  categoriaId: number;
  codigoBarras: string | null;
  especie: Especie | null;
  tipoVenda: TipoVenda;
  preco: number;
  exigeReceita: boolean;
  controlaValidade: boolean;
  controlado: boolean;
  estoqueMinimo: number;
  ativo?: boolean;
}

export interface EstoqueItem {
  produtoId: number;
  nome: string;
  categoria: string;
  tipoVenda: TipoVenda;
  saldo: number;
  estoqueMinimo: number;
  abaixoDoMinimo: boolean;
  proximaValidade: string | null;
  ativo: boolean;
}

export interface Lote {
  id: number;
  codigo: string;
  validade: string | null;
  quantidade: number;
}

export interface Movimentacao {
  id: number;
  tipo: TipoMovimentacao;
  quantidade: number;
  lote: string;
  /** Só vem preenchido para o dono. */
  custoUnitario: number | null;
  motivo: string | null;
  usuario: string;
  criadoEm: string;
}

export interface EstoqueProduto {
  produto: Produto;
  saldo: number;
  lotes: Lote[];
  movimentacoes: Movimentacao[];
}

export interface AlertaValidade {
  produtoId: number;
  produto: string;
  tipoVenda: TipoVenda;
  loteId: number;
  lote: string;
  validade: string;
  dias: number;
  quantidade: number;
}

export interface AlertasEstoque {
  validade: AlertaValidade[];
  reposicao: EstoqueItem[];
}

export interface EntradaPedido {
  produtoId: number;
  tipo?: 'ENTRADA' | 'AJUSTE_POSITIVO';
  quantidade: number;
  lote: string | null;
  validade: string | null;
  custoUnitario: number | null;
  motivo: string | null;
}

export interface BaixaPedido {
  produtoId: number;
  quantidade: number;
  tipo: 'AJUSTE_NEGATIVO' | 'PERDA';
  loteId: number | null;
  motivo: string;
}

export const NOME_MOVIMENTACAO: Record<TipoMovimentacao, string> = {
  ENTRADA: 'Entrada',
  AJUSTE_POSITIVO: 'Ajuste (+)',
  AJUSTE_NEGATIVO: 'Ajuste (−)',
  PERDA: 'Perda',
  VENDA: 'Venda',
  PEDIDO: 'Pedido online',
  DEVOLUCAO_PEDIDO: 'Devolução de pedido',
};

// ---- Fase 3: balcão e caixa ----

export type FormaPagamento = 'DINHEIRO' | 'PIX' | 'DEBITO' | 'CREDITO';
export type TipoDesconto = 'VALOR' | 'PERCENTUAL';
export type StatusCaixa = 'ABERTO' | 'FECHADO';
export type TipoLancamentoCaixa = 'SANGRIA' | 'SUPRIMENTO';

export const NOME_FORMA: Record<FormaPagamento, string> = {
  DINHEIRO: 'Dinheiro',
  PIX: 'Pix',
  DEBITO: 'Débito',
  CREDITO: 'Crédito',
};

export interface ItemVendaPedido {
  produtoId: number;
  /** Unidades, ou gramas no granel. */
  quantidade: number;
  receitaConferida: boolean;
  /** Receita da veterinária que esta linha atende (Fase 5). */
  prescricaoItemId?: number | null;
}

export interface VendaPedido {
  clienteId: number | null;
  itens: ItemVendaPedido[];
  descontoTipo: TipoDesconto | null;
  descontoValor: number | null;
  formaPagamento: FormaPagamento;
  parcelas: number | null;
  valorRecebido: number | null;
}

export interface ItemVenda {
  produtoId: number;
  nome: string;
  tipoVenda: TipoVenda;
  quantidade: number;
  precoUnitario: number;
  total: number;
  receitaConferida: boolean;
}

export interface Venda {
  id: number;
  caixaId: number;
  criadoEm: string;
  vendedor: string;
  clienteId: number | null;
  cliente: string | null;
  itens: ItemVenda[];
  subtotal: number;
  desconto: number;
  total: number;
  formaPagamento: FormaPagamento;
  parcelas: number;
  valorRecebido: number | null;
  troco: number | null;
  /** Só para o dono. */
  taxaPercentual: number | null;
  taxaValor: number | null;
}

export interface VendaResumo {
  id: number;
  criadoEm: string;
  vendedor: string;
  cliente: string | null;
  total: number;
  formaPagamento: FormaPagamento;
  parcelas: number;
}

export interface LancamentoCaixa {
  id: number;
  tipo: TipoLancamentoCaixa;
  valor: number;
  motivo: string;
  usuario: string;
  criadoEm: string;
}

export interface ResumoForma {
  forma: FormaPagamento;
  quantidade: number;
  total: number;
  taxas: number | null;
}

export interface Caixa {
  id: number;
  status: StatusCaixa;
  abertoPor: string;
  abertoEm: string;
  valorAbertura: number;
  quantidadeVendas: number;
  totalVendas: number;
  porForma: ResumoForma[];
  suprimentos: number;
  sangrias: number;
  dinheiroEsperado: number;
  /** Só para o dono. */
  taxas: number | null;
  liquido: number | null;
  lancamentos: LancamentoCaixa[];
  fechadoPor: string | null;
  fechadoEm: string | null;
  valorContado: number | null;
  diferenca: number | null;
  justificativa: string | null;
}

export interface CaixaResumo {
  id: number;
  status: StatusCaixa;
  abertoEm: string;
  abertoPor: string;
  fechadoEm: string | null;
  diferenca: number | null;
}

export interface TaxaCartao {
  forma: 'DEBITO' | 'CREDITO';
  parcelas: number;
  percentual: number;
}

// ---- Fase 4: loja online ----

export type TipoPedido = 'ENTREGA' | 'RETIRADA';
export type StatusPedido = 'RECEBIDO' | 'SEPARANDO' | 'SAIU_PARA_ENTREGA' | 'ENTREGUE' | 'RESERVADO' | 'RETIRADO'
  | 'EXPIRADO' | 'CANCELADO';
export type MetodoPagamentoOnline = 'PIX' | 'CARTAO';

export interface ItemPedidoPedido {
  produtoId: number;
  /** Unidades, ou gramas no granel. */
  quantidade: number;
}

export interface PedidoPedido {
  tipo: TipoPedido;
  itens: ItemPedidoPedido[];
  dataRetirada: string | null;
  usarCredito: boolean;
  pagamento: { metodo: MetodoPagamentoOnline; simularRecusa: boolean } | null;
}

export interface ItemPedido {
  produtoId: number;
  nome: string;
  tipoVenda: TipoVenda;
  quantidade: number;
  precoUnitario: number;
  total: number;
}

export interface EventoPedido {
  status: StatusPedido;
  descricao: string;
  em: string;
}

export interface Pedido {
  id: number;
  tipo: TipoPedido;
  status: StatusPedido;
  statusDescricao: string;
  cliente: string;
  itens: ItemPedido[];
  subtotal: number;
  frete: number;
  total: number;
  sinal: number | null;
  restante: number | null;
  creditoUsado: number;
  pagoOnline: number;
  metodoOnline: MetodoPagamentoOnline | null;
  dataRetirada: string | null;
  enderecoEntrega: string | null;
  eventos: EventoPedido[];
  /** Próximo passo da entrega (só para a equipe). */
  proximoStatus: StatusPedido | null;
  podeCancelar: boolean;
  retiradaForma: FormaPagamento | null;
  retiradaValor: number | null;
  retiradaTroco: number | null;
  /** Só para o dono. */
  retiradaTaxaValor: number | null;
  criadoEm: string;
}

export interface PedidoResumo {
  id: number;
  tipo: TipoPedido;
  status: StatusPedido;
  statusDescricao: string;
  cliente: string;
  total: number;
  restante: number | null;
  dataRetirada: string | null;
  criadoEm: string;
}

export interface EntregaCep {
  cep: string;
  atende: boolean;
  regiao: string | null;
  frete: number | null;
}

export interface Credito {
  saldo: number;
  extrato: { valor: number; motivo: string; pedidoId: number | null; em: string }[];
}

export interface Avisos {
  naoLidas: number;
  avisos: { id: number; texto: string; pedidoId: number | null; lida: boolean; em: string }[];
}

export interface Recompra {
  produto: Produto;
  ultimaCompra: string;
  vezes: number;
}

export const NOME_STATUS: Record<StatusPedido, string> = {
  RECEBIDO: 'Pedido recebido',
  SEPARANDO: 'Separando',
  SAIU_PARA_ENTREGA: 'Saiu para entrega',
  ENTREGUE: 'Entregue',
  RESERVADO: 'Reservado',
  RETIRADO: 'Retirado',
  EXPIRADO: 'Expirado',
  CANCELADO: 'Cancelado',
};

// ---- Fase 5: clínica ----

export type TipoAtendimento = 'CONSULTA' | 'RETORNO' | 'VACINACAO' | 'CIRURGIA' | 'EUTANASIA';
export type StatusAtendimento = 'RASCUNHO' | 'ASSINADO';
export type TipoTermo = 'ANESTESIA' | 'CIRURGIA' | 'EUTANASIA';
export type StatusTermo = 'ASSINADO' | 'RECUSADO';
export type TipoVacina = 'V8' | 'V10' | 'ANTIRRABICA' | 'GRIPE_CANINA' | 'GIARDIA' | 'V4' | 'V5' | 'FELV';
export type StatusExame = 'A_CONFERIR' | 'CONFERIDO';

export interface PetClinica {
  id: number;
  nome: string;
  especie: Especie;
  raca: string;
  sexo: Sexo;
  dataNascimento: string;
  castrado: boolean;
  tutorId: number;
  tutor: string;
  /** null quando o tutor pediu a exclusão do cadastro. */
  tutorTelefone: string | null;
  /** false: pet arquivado, só para consulta. */
  ativo: boolean;
}

export interface FichaClinicaPedido {
  alergias: string | null;
  problemasAtivos: string | null;
  usoContinuo: string | null;
  pendencias: string | null;
  /** Trava otimista: a versão que a tela leu (null = pet ainda sem ficha). */
  versao: number | null;
}

export interface FichaClinica extends FichaClinicaPedido {
  atualizadoPor: string | null;
  atualizadoEm: string | null;
}

export interface AtendimentoResumo {
  id: number;
  petId: number;
  pet: string;
  tutor: string;
  tipo: TipoAtendimento;
  status: StatusAtendimento;
  veterinaria: string;
  queixa: string | null;
  iniciadoEm: string;
  assinadoEm: string | null;
  /** Termo já usado neste atendimento: cada termo serve para um procedimento só. */
  termoId: number | null;
}

export interface Vacina {
  id: number;
  tipo: TipoVacina;
  nome: string;
  aplicadaEm: string;
  proximaDose: string | null;
  lote: string | null;
  naLoja: boolean;
  registradoPor: string;
  /** Dose que ainda gera lembrete: a mais recente do grupo, sem contar as anuladas. */
  vigente: boolean;
  /** Preenchido quando o registro foi anulado (só a veterinária vê). */
  motivoAnulacao: string | null;
}

export interface VacinaPedido {
  tipo: TipoVacina;
  aplicadaEm: string;
  /** Vazia: a API usa o intervalo padrão da vacina. */
  proximaDose: string | null;
  lote: string | null;
  naLoja: boolean;
}

export interface VacinaProxima {
  vacinaId: number;
  petId: number;
  pet: string;
  tutor: string;
  tutorTelefone: string;
  tipo: TipoVacina;
  nome: string;
  proximaDose: string;
  atrasada: boolean;
}

export interface TermoPedido {
  tipo: TipoTermo;
  procedimento: string;
  riscos: string;
  status: StatusTermo;
  responsavelNome: string;
  testemunha1: string | null;
  testemunha2: string | null;
}

export interface Termo extends TermoPedido {
  id: number;
  petId: number;
  pet: string;
  tutor: string;
  registradoPor: string;
  registradoEm: string;
}

export interface FichaPet {
  pet: PetClinica;
  alertas: FichaClinica;
  atendimentos: AtendimentoResumo[];
  vacinas: Vacina[];
  termos: Termo[];
}

export interface PrescricaoPedido {
  produtoId: number;
  /** Unidades, ou gramas no granel. */
  quantidade: number;
  posologia: string;
  numeroNotificacao: string | null;
}

export interface Prescricao extends PrescricaoPedido {
  id: number;
  produto: string;
  tipoVenda: TipoVenda;
  controlado: boolean;
}

export interface ExamePedido {
  id: number;
  exameTipoId: number;
  exame: string;
  parceiroIndicadoId: number;
  parceiroIndicado: string;
  valorCobrado: number;
}

export interface Adendo {
  id: number;
  texto: string;
  autora: string;
  crmv: string;
  criadoEm: string;
}

/** Campos SOAP: Subjetivo, Objetivo, Avaliação e Plano. */
export interface Atendimento {
  id: number;
  /** Trava otimista: volta para a API a cada salvamento; se mudou em outra tela, 409. */
  versao: number;
  tipo: TipoAtendimento;
  status: StatusAtendimento;
  pet: PetClinica;
  veterinaria: string;
  crmv: string | null;
  termo: Termo | null;
  queixa: string | null;
  subjetivo: string | null;
  objetivo: string | null;
  pesoKg: number | null;
  temperatura: number | null;
  avaliacao: string | null;
  plano: string | null;
  proximosPassos: string | null;
  iniciadoEm: string;
  assinadoEm: string | null;
  prescricoes: Prescricao[];
  exames: ExamePedido[];
  adendos: Adendo[];
  podeEditar: boolean;
}

export interface AtendimentoPedido {
  versao: number;
  queixa: string | null;
  subjetivo: string | null;
  objetivo: string | null;
  pesoKg: number | null;
  temperatura: number | null;
  avaliacao: string | null;
  plano: string | null;
  proximosPassos: string | null;
  termoId: number | null;
  prescricoes: PrescricaoPedido[];
  exames: { exameTipoId: number; parceiroId: number }[];
}

export interface ExameTipo {
  id: number;
  nome: string;
  preco: number;
}

export interface Parceiro {
  id: number;
  nome: string;
  telefone: string | null;
}

/** O dono vê o exame e o dinheiro, sem conteúdo clínico. */
export interface ExameDono {
  id: number;
  exame: string;
  pet: string;
  data: string;
  status: StatusExame;
  parceiroIndicadoId: number;
  parceiroIndicado: string;
  parceiro: string | null;
  valorCobrado: number;
  custo: number | null;
  margem: number | null;
}

export interface MargemExames {
  de: string;
  ate: string;
  quantidade: number;
  cobrado: number;
  custo: number;
  margem: number;
  porParceiro: { parceiro: string; quantidade: number; cobrado: number; custo: number; margem: number }[];
}

export interface ReceitaBalcao {
  prescricaoItemId: number;
  petId: number;
  pet: string;
  produtoId: number;
  produto: string;
  tipoVenda: TipoVenda;
  preco: number;
  controlado: boolean;
  quantidade: number;
  posologia: string;
  numeroNotificacao: string | null;
  veterinaria: string;
  emitidaEm: string;
  vendida: boolean;
}

export const NOME_ATENDIMENTO: Record<TipoAtendimento, string> = {
  CONSULTA: 'Consulta',
  RETORNO: 'Retorno',
  VACINACAO: 'Vacinação',
  CIRURGIA: 'Cirurgia',
  EUTANASIA: 'Eutanásia',
};

export const NOME_TERMO: Record<TipoTermo, string> = {
  ANESTESIA: 'Anestesia',
  CIRURGIA: 'Cirurgia',
  EUTANASIA: 'Eutanásia',
};

/** Mesmas vacinas, nomes, grupos, espécies e intervalo do enum TipoVacina da API. */
export const VACINAS: Record<TipoVacina, { nome: string; grupo: string; especies: Especie[]; intervaloDias: number }> = {
  V8: { nome: 'V8 (polivalente)', grupo: 'POLIVALENTE_CANINA', especies: ['CAO'], intervaloDias: 365 },
  V10: { nome: 'V10 (polivalente)', grupo: 'POLIVALENTE_CANINA', especies: ['CAO'], intervaloDias: 365 },
  ANTIRRABICA: { nome: 'Antirrábica', grupo: 'ANTIRRABICA', especies: ['CAO', 'GATO'], intervaloDias: 365 },
  GRIPE_CANINA: { nome: 'Gripe canina', grupo: 'GRIPE_CANINA', especies: ['CAO'], intervaloDias: 365 },
  GIARDIA: { nome: 'Giárdia', grupo: 'GIARDIA', especies: ['CAO'], intervaloDias: 365 },
  V4: { nome: 'V4 (felina)', grupo: 'POLIVALENTE_FELINA', especies: ['GATO'], intervaloDias: 365 },
  V5: { nome: 'V5 (felina)', grupo: 'POLIVALENTE_FELINA', especies: ['GATO'], intervaloDias: 365 },
  FELV: { nome: 'FeLV (leucemia felina)', grupo: 'FELV', especies: ['GATO'], intervaloDias: 365 },
};

// ---------- Fase 6: retenção e painel ----------

export type TipoMensagem = 'PEDIDO' | 'RESERVA' | 'VACINA' | 'SUMIDO';
export type StatusMensagem = 'PENDENTE' | 'ENVIANDO' | 'ENVIADA' | 'FALHOU' | 'CANCELADA';

export interface Mensagem {
  id: number;
  clienteId: number;
  cliente: string;
  tipo: TipoMensagem;
  texto: string;
  status: StatusMensagem;
  tentativas: number;
  motivo: string | null;
  criadoEm: string;
  enviadaEm: string | null;
  podeReenviar: boolean;
}

export interface ClienteSumido {
  clienteId: number;
  cliente: string;
  telefone: string;
  ultimaVisita: string;
  dias: number;
  aceitaWhatsapp: boolean;
  avisado: boolean;
  mensagem: string;
}

export type OrigemVenda = 'BALCAO' | 'ENTREGA' | 'RETIRADA';

export interface DiaDeVenda {
  dia: string;
  total: number;
}

export interface Painel {
  de: string;
  ate: string;
  vendas: number;
  faturamento: number;
  ticketMedio: number;
  taxas: number;
  liquido: number;
  faturamentoAnterior: number;
  porDia: DiaDeVenda[];
  porOrigem: { origem: OrigemVenda; quantidade: number; total: number }[];
  produtos: {
    produtoId: number; nome: string; tipoVenda: TipoVenda; quantidade: number; total: number; custo: number | null; margem: number | null;
  }[];
  margemProdutos: { vendido: number; custo: number; margem: number; semCusto: number };
  exames: MargemExames;
  agora: {
    caixaAberto: boolean; dinheiroEsperado: number | null; entregasEmAndamento: number; retiradasHoje: number;
    reposicao: EstoqueItem[]; vacinasVencendo: number; clientesSumidos: number; mensagensComFalha: number;
  };
}

export interface AreaEntrega {
  cepPrefixo: string;
  regiao: string;
}
