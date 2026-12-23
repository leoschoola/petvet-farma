/**
 * Clínica no modo demonstração. Mesmas regras, ordem de checagem, status e mensagens da API
 * (ClinicaService, VacinaService, TermoService, ExameService, ReceitaService). Mudou lá, muda aqui.
 */
import {
  VACINAS, type Especie, type Perfil, type Sexo, type StatusAtendimento, type StatusExame, type StatusTermo,
  type TipoAtendimento, type TipoTermo, type TipoVacina,
} from '../tipos';
import type { VendaDb } from './balcao';
import { hojeIso, proximoId, texto, type EstoqueDb, type Ferramentas, type ProdutoDb } from './catalogo';
import { LOJA, RACAS } from './dados';
import { gerarPdf } from './pdf';

interface FichaDb {
  petId: number; alergias: string | null; problemasAtivos: string | null; usoContinuo: string | null;
  pendencias: string | null; atualizadoPor: number; atualizadoEm: string; versao: number;
}
interface PrescricaoDb { id: number; produtoId: number; produtoNome: string; quantidade: number; posologia: string; numeroNotificacao: string | null }
interface PedidoExameDb {
  id: number; exameTipoId: number; parceiroIndicadoId: number; valorCobrado: number; status: StatusExame;
  parceiroId: number | null; custo: number | null;
}
interface AdendoDb { id: number; texto: string; autorId: number; crmv: string; criadoEm: string }
interface AtendimentoDb {
  id: number; petId: number; veterinarioId: number; tipo: TipoAtendimento; status: StatusAtendimento; versao: number;
  termoId: number | null; queixa: string | null; subjetivo: string | null; objetivo: string | null; pesoKg: number | null;
  temperatura: number | null; avaliacao: string | null; plano: string | null; proximosPassos: string | null;
  iniciadoEm: string; assinadoEm: string | null; crmvAssinatura: string | null;
  /** Retrato do paciente na assinatura: o documento não muda se o cadastro mudar depois. */
  pacienteNome: string | null; pacienteDescricao: string | null; tutorNome: string | null;
  prescricoes: PrescricaoDb[]; exames: PedidoExameDb[]; adendos: AdendoDb[];
}
interface VacinaDb {
  id: number; petId: number; tipo: TipoVacina; aplicadaEm: string; proximaDose: string | null; lote: string | null;
  naLoja: boolean; registradoPor: number; motivoAnulacao: string | null;
}
interface TermoDb {
  id: number; petId: number; tipo: TipoTermo; procedimento: string; riscos: string; status: StatusTermo;
  responsavelNome: string; testemunha1: string | null; testemunha2: string | null; registradoPor: number; registradoEm: string;
}
interface ParceiroDb { id: number; nome: string; telefone: string | null; ativo: boolean }
export interface ClinicaDb {
  fichas: FichaDb[]; atendimentos: AtendimentoDb[]; vacinas: VacinaDb[]; termos: TermoDb[]; parceiros: ParceiroDb[];
  /** Sequência única de ids de receita e de pedido de exame (no banco são duas tabelas). */
  sequenciaClinica: number;
}

/** O que a clínica lê do resto do banco. */
interface PetBase {
  id: number; clienteId: number; nome: string; especie: Especie; racaId: number; sexo: Sexo; dataNascimento: string;
  castrado: boolean; ativo: boolean;
}
type Db = EstoqueDb & ClinicaDb & {
  pets: PetBase[]; clientes: { id: number; nome: string; cpf: string; telefone: string; anonimizadoEm?: string }[]; vendas: VendaDb[];
};
export interface FerramentasClinica extends Ferramentas {
  nomeCliente: (id: number) => string | null;
  crmv: (usuarioId: number) => string | null;
  /** 403 se for um cliente olhando dados de outro. */
  posseCliente: (clienteId: number) => void;
}

/** Mesma tabela da migração V6. */
const EXAMES = [
  { id: 1, nome: 'Ultrassom abdominal', preco: 180 },
  { id: 2, nome: 'Raio-X (2 incidências)', preco: 150 },
  { id: 3, nome: 'Ecocardiograma', preco: 250 },
];
const DIAS_RECEITA = 180;
const TIPOS: TipoAtendimento[] = ['CONSULTA', 'RETORNO', 'VACINACAO', 'CIRURGIA', 'EUTANASIA'];
const TIPOS_TERMO: TipoTermo[] = ['ANESTESIA', 'CIRURGIA', 'EUTANASIA'];

const somarDias = (iso: string, dias: number) => {
  const [a, m, d] = iso.split('-').map(Number);
  return new Date(a, m - 1, d + dias).toLocaleDateString('sv-SE');
};
const haDias = (dias: number, minutos = 0) => new Date(Date.now() - dias * 86_400_000 + minutos * 60_000).toISOString();
const vazio = (v: unknown) => texto(v) || null;
const numero = (v: unknown): number | null => (typeof v === 'number' && Number.isFinite(v) ? v : null);
const casas = (v: number, n: number) => Math.abs(Math.round(v * 10 ** n) - v * 10 ** n) < 1e-6;
const centavos = (v: number) => Math.round(v * 100);

/** Mesma carga do R__dados_demo_clinica.sql. */
export function semearClinica(): ClinicaDb {
  const hoje = hojeIso();
  return {
    fichas: [{ petId: 1, alergias: 'Dipirona (vômito)', problemasAtivos: 'Displasia de quadril leve',
      usoContinuo: 'Condroitina 1x ao dia', pendencias: 'Repetir raio-X do quadril', atualizadoPor: 3, atualizadoEm: new Date().toISOString(), versao: 0 }],
    vacinas: [
      { id: 1, petId: 1, tipo: 'V10', aplicadaEm: somarDias(hoje, -350), proximaDose: somarDias(hoje, 15), lote: 'V10-88', naLoja: true, registradoPor: 3, motivoAnulacao: null },
      { id: 2, petId: 1, tipo: 'ANTIRRABICA', aplicadaEm: somarDias(hoje, -375), proximaDose: somarDias(hoje, -10), lote: 'AR-31', naLoja: true, registradoPor: 3, motivoAnulacao: null },
      { id: 3, petId: 2, tipo: 'V4', aplicadaEm: somarDias(hoje, -100), proximaDose: somarDias(hoje, 265), lote: 'V4-07', naLoja: true, registradoPor: 3, motivoAnulacao: null },
    ],
    termos: [],
    parceiros: [
      { id: 1, nome: 'Imagem Vet Sul', telefone: '11900000011', ativo: true },
      { id: 2, nome: 'Raio-X Pet Móvel', telefone: '11900000012', ativo: true },
    ],
    atendimentos: [{
      id: 1, petId: 1, veterinarioId: 3, tipo: 'CONSULTA', status: 'ASSINADO', versao: 1, termoId: null,
      queixa: 'Mancando da pata traseira', subjetivo: 'Tutora relata que manca depois do passeio há 4 dias.',
      objetivo: 'Dor leve à extensão do quadril direito. Demais parâmetros normais.', pesoKg: 31.4, temperatura: 38.6,
      avaliacao: 'Crise de dor por displasia de quadril leve.', plano: 'Repouso por 10 dias e antibiótico para a ferida da pata.',
      proximosPassos: 'Reavaliar em 15 dias; se ainda mancar, pedir raio-X.', iniciadoEm: haDias(3), assinadoEm: haDias(3, 35),
      crmvAssinatura: 'CRMV-SP 00000', pacienteNome: 'Thor', pacienteDescricao: 'cão, Labrador Retriever', tutorNome: 'Ana Souza',
      prescricoes: [{ id: 1, produtoId: 7, produtoNome: 'Amoxicilina veterinária 250 mg', quantidade: 1, posologia: '1 comprimido a cada 12 horas por 7 dias', numeroNotificacao: null }],
      exames: [], adendos: [],
    }],
    sequenciaClinica: 1,
  };
}

/** Quantas vendas já levaram esta receita (cada uma sai uma vez só). */
const jaVendida = (db: { vendas: VendaDb[] }, prescricaoId: number) =>
  db.vendas.some((v) => v.itens.some((i) => i.prescricaoItemId === prescricaoId));

/** VendaService.conferirReceita: receita assinada, do produto, do cliente, na validade e na quantidade. */
export function conferirReceita(db: EstoqueDb & ClinicaDb & { vendas: VendaDb[] }, item: Record<string, unknown>, p: ProdutoDb,
  clienteId: number | null, f: { erro: Ferramentas['erro'] }): boolean {
  if (item.prescricaoItemId == null) return false;
  const a = db.atendimentos.find((x) => x.status === 'ASSINADO' && x.prescricoes.some((r) => r.id === item.prescricaoItemId));
  const receita = a?.prescricoes.find((r) => r.id === item.prescricaoItemId);
  if (!a || !receita) throw f.erro(422, 'receita não encontrada');
  if (receita.produtoId !== p.id) throw f.erro(422, 'a receita é de outro produto');
  const tutorId = (db as unknown as Db).pets.find((x) => x.id === a.petId)?.clienteId;
  if (clienteId === null || tutorId !== clienteId) {
    throw f.erro(422, 'a receita é de outro cliente: escolha na venda o tutor do pet');
  }
  if ((a.assinadoEm as string) < haDias(DIAS_RECEITA)) {
    throw f.erro(422, `receita com mais de ${DIAS_RECEITA} dias: o pet precisa passar pela veterinária de novo`);
  }
  // O produto pode ter virado controlado depois da receita: sem o número da notificação, não sai.
  if (p.controlado && !receita.numeroNotificacao) {
    throw f.erro(422, 'a receita não tem o número da notificação (MAPA): peça uma nova à veterinária');
  }
  if ((item.quantidade as number) > receita.quantidade) {
    throw f.erro(422, `a receita é de ${receita.quantidade} ${p.tipoVenda === 'GRANEL' ? 'g' : 'un.'}: não dá para vender mais que isso`);
  }
  if (jaVendida(db, receita.id)) throw f.erro(409, 'esta receita já saiu em outra venda');
  return true;
}

export async function rotearClinica(db: Db, metodo: string, caminho: string, busca: URLSearchParams,
  corpo: Record<string, unknown>, f: FerramentasClinica): Promise<Response | null> {
  let m: RegExpMatchArray | null;
  const VET: Perfil = 'VETERINARIO';
  const rota = (verbo: string, padrao: RegExp) => metodo === verbo && (m = caminho.match(padrao)) !== null;
  const id = () => Number(m![1]);

  // ---------- buscas e conversões ----------
  /** Para ler: o prontuário continua acessível mesmo com o pet desativado (guarda de 5 anos). */
  const buscarPet = (petId: number): PetBase => {
    const pet = db.pets.find((p) => p.id === petId);
    if (!pet) throw f.erro(404, 'pet não encontrado');
    return pet;
  };
  const buscarPetAtivo = (petId: number): PetBase => {
    const pet = buscarPet(petId);
    if (!pet.ativo) throw f.erro(422, 'este pet está desativado');
    return pet;
  };
  const petDe = (petId: number) => db.pets.find((p) => p.id === petId) as PetBase;
  const removido = (clienteId: number) => db.clientes.some((c) => c.id === clienteId && c.anonimizadoEm);
  const petDto = (p: PetBase) => {
    const tutor = db.clientes.find((c) => c.id === p.clienteId);
    return { id: p.id, nome: p.nome, especie: p.especie, raca: RACAS.find((r) => r.id === p.racaId)?.nome ?? '', sexo: p.sexo,
      dataNascimento: p.dataNascimento, castrado: p.castrado, tutorId: p.clienteId, tutor: tutor?.nome ?? '', tutorTelefone: tutor?.telefone || null, ativo: p.ativo };
  };
  const combina = (p: PetBase, termo: string) => {
    const t = termo.toLowerCase();
    const cpf = termo.replace(/\D/g, '');
    const tutor = db.clientes.find((c) => c.id === p.clienteId);
    return p.nome.toLowerCase().includes(t) || !!tutor?.nome.toLowerCase().includes(t)
      || (cpf.length >= 3 && !!tutor?.cpf.startsWith(cpf));
  };
  const resumoDto = (a: AtendimentoDb) => ({
    id: a.id, petId: a.petId, pet: petDe(a.petId).nome, tutor: f.nomeCliente(petDe(a.petId).clienteId) ?? '', tipo: a.tipo,
    status: a.status, veterinaria: f.nomeUsuario(a.veterinarioId), queixa: a.queixa, iniciadoEm: a.iniciadoEm, assinadoEm: a.assinadoEm,
    termoId: a.termoId,
  });
  /** A dose mais recente do grupo (V8 e V10 se substituem), sem contar as anuladas. */
  const vigente = (v: VacinaDb) =>
    vacinasDoPet(v.petId).find((x) => !x.motivoAnulacao && VACINAS[x.tipo].grupo === VACINAS[v.tipo].grupo)?.id === v.id;
  const vacinaDto = (v: VacinaDb) => ({ id: v.id, tipo: v.tipo, nome: VACINAS[v.tipo].nome, aplicadaEm: v.aplicadaEm,
    proximaDose: v.proximaDose, lote: v.lote, naLoja: v.naLoja, registradoPor: f.nomeUsuario(v.registradoPor),
    vigente: vigente(v), motivoAnulacao: v.motivoAnulacao });
  const termoDto = (t: TermoDb) => ({ ...t, pet: petDe(t.petId).nome, tutor: f.nomeCliente(petDe(t.petId).clienteId) ?? '',
    registradoPor: f.nomeUsuario(t.registradoPor) });
  const fichaDto = (petId: number) => {
    const x = db.fichas.find((y) => y.petId === petId);
    return { alergias: x?.alergias ?? null, problemasAtivos: x?.problemasAtivos ?? null, usoContinuo: x?.usoContinuo ?? null,
      pendencias: x?.pendencias ?? null, atualizadoPor: x ? f.nomeUsuario(x.atualizadoPor) : null, atualizadoEm: x?.atualizadoEm ?? null,
      versao: x?.versao ?? null };
  };
  const doPet = <T extends { petId: number }>(lista: T[], petId: number) => lista.filter((x) => x.petId === petId);
  const vacinasDoPet = (petId: number) => doPet(db.vacinas, petId)
    .sort((a, b) => b.aplicadaEm.localeCompare(a.aplicadaEm) || b.id - a.id);
  const atendimentosDoPet = (petId: number) => doPet(db.atendimentos, petId).sort((a, b) => b.iniciadoEm.localeCompare(a.iniciadoEm));
  const produto = (pid: number) => db.produtos.find((p) => p.id === pid);
  const parceiro = (pid: number | null) => db.parceiros.find((p) => p.id === pid);
  const podeEditar = (a: AtendimentoDb) => a.status === 'RASCUNHO' && a.veterinarioId === f.quem?.id;
  const atendimentoDto = (a: AtendimentoDb) => {
    const termo = db.termos.find((t) => t.id === a.termoId);
    return {
      id: a.id, versao: a.versao, tipo: a.tipo, status: a.status, pet: petDto(petDe(a.petId)),
      veterinaria: f.nomeUsuario(a.veterinarioId), crmv: a.crmvAssinatura, termo: termo ? termoDto(termo) : null, queixa: a.queixa,
      subjetivo: a.subjetivo, objetivo: a.objetivo, pesoKg: a.pesoKg, temperatura: a.temperatura, avaliacao: a.avaliacao,
      plano: a.plano, proximosPassos: a.proximosPassos, iniciadoEm: a.iniciadoEm, assinadoEm: a.assinadoEm,
      prescricoes: a.prescricoes.map(({ produtoNome, ...r }) => ({ ...r, produto: produtoNome,
        tipoVenda: produto(r.produtoId)?.tipoVenda ?? 'UNIDADE', controlado: produto(r.produtoId)?.controlado ?? false })),
      exames: a.exames.map((e) => ({ id: e.id, exameTipoId: e.exameTipoId, exame: EXAMES.find((x) => x.id === e.exameTipoId)?.nome ?? '',
        parceiroIndicadoId: e.parceiroIndicadoId, parceiroIndicado: parceiro(e.parceiroIndicadoId)?.nome ?? '', valorCobrado: e.valorCobrado })),
      adendos: a.adendos.map((x) => ({ id: x.id, texto: x.texto, autora: f.nomeUsuario(x.autorId), crmv: x.crmv, criadoEm: x.criadoEm })),
      podeEditar: podeEditar(a),
    };
  };
  const buscarAtendimento = (aid: number) => {
    const a = db.atendimentos.find((x) => x.id === aid);
    if (!a) throw f.erro(404, 'atendimento não encontrado');
    return a;
  };
  /** Veterinária lê tudo; tutor só o assinado do próprio pet. */
  const paraLer = (aid: number) => {
    const quem = f.exigirPerfil(VET, 'CLIENTE');
    const a = buscarAtendimento(aid);
    if (quem.perfil === VET) return a;
    f.posseCliente(petDe(a.petId).clienteId);
    if (a.status === 'RASCUNHO') throw f.erro(404, 'atendimento não encontrado');
    return a;
  };
  const paraEditar = (aid: number, versao: number, usuarioId: number) => {
    const a = buscarAtendimento(aid);
    if (a.veterinarioId !== usuarioId) throw f.erro(403, 'só a veterinária que abriu o atendimento edita o rascunho');
    if (a.status !== 'RASCUNHO') throw f.erro(422, 'prontuário assinado não muda: registre um adendo');
    if (a.versao !== versao) throw f.erro(409, 'o rascunho mudou em outra tela: recarregue para não perder nada');
    return a;
  };
  const pdf = (titulo: string, linhas: (string | null)[]) => {
    const e = LOJA.endereco;
    const cabecalho = `${LOJA.nome}\n${e.logradouro}, ${e.numero} - ${e.bairro}, ${e.cidade} - ${e.uf}\n`;
    return new Response(gerarPdf(titulo, [cabecalho, ...linhas.filter((l) => l !== null)].join('\n')),
      { status: 200, headers: { 'Content-Type': 'application/pdf' } });
  };
  const dataHora = (iso: string) => new Date(iso).toLocaleString('pt-BR', { dateStyle: 'short', timeStyle: 'short' });
  const secao = (titulo: string, corpoTexto: string | null) => (corpoTexto ? `\n${titulo}\n${corpoTexto}` : null);
  const assinatura = (nome: string, detalhe: string) => `\n\n______________________________________\n${nome}\n${detalhe}`;
  const tamanho = (campo: string, v: unknown, max: number): [string, boolean, string] =>
    [campo, texto(v).length > max, `tamanho deve ser entre 0 e ${max}`];

  // ---------- ficha ----------
  if (metodo === 'GET' && caminho === '/clinica/pets') {
    f.exigirPerfil(VET);
    const termo = (busca.get('busca') ?? '').trim();
    return f.json(200, db.pets
      .filter((p) => (p.ativo || removido(p.clienteId)) && combina(p, termo))
      .sort((a, b) => a.nome.localeCompare(b.nome)).slice(0, 30).map(petDto));
  }
  if (rota('GET', /^\/pets\/(\d+)\/ficha$/)) {
    f.exigirPerfil(VET);
    const pet = buscarPet(id());
    return f.json(200, { pet: petDto(pet), alertas: fichaDto(pet.id), atendimentos: atendimentosDoPet(pet.id).map(resumoDto),
      vacinas: vacinasDoPet(pet.id).map(vacinaDto),
      termos: doPet(db.termos, pet.id).sort((a, b) => b.id - a.id).map(termoDto) });
  }
  if (rota('PUT', /^\/pets\/(\d+)\/ficha-clinica$/)) {
    f.exigirLogin();
    f.validar(['alergias', 'problemasAtivos', 'usoContinuo', 'pendencias'].map((c) => tamanho(c, corpo[c], 500)));
    const quem = f.exigirPerfil(VET);
    const pet = buscarPetAtivo(id());
    const atual = db.fichas.find((x) => x.petId === pet.id);
    if ((atual?.versao ?? null) !== numero(corpo.versao)) {
      throw f.erro(409, 'os alertas mudaram em outra tela: recarregue para não perder nada');
    }
    db.fichas = db.fichas.filter((x) => x.petId !== pet.id);
    db.fichas.push({ petId: pet.id, alergias: vazio(corpo.alergias), problemasAtivos: vazio(corpo.problemasAtivos),
      usoContinuo: vazio(corpo.usoContinuo), pendencias: vazio(corpo.pendencias), atualizadoPor: quem.id, atualizadoEm: new Date().toISOString(),
      versao: atual ? atual.versao + 1 : 0 });
    f.salvar();
    return f.json(200, fichaDto(pet.id));
  }
  if (rota('GET', /^\/pets\/(\d+)\/prontuario$/)) {
    f.exigirPerfil('CLIENTE');
    const pet = buscarPet(id());
    f.posseCliente(pet.clienteId);
    return f.json(200, atendimentosDoPet(pet.id).filter((a) => a.status === 'ASSINADO').map(resumoDto));
  }

  // ---------- atendimento ----------
  if (rota('POST', /^\/pets\/(\d+)\/atendimentos$/)) {
    f.exigirLogin();
    f.validar([['tipo', !TIPOS.includes(corpo.tipo as TipoAtendimento), 'escolha o tipo de atendimento']]);
    const quem = f.exigirPerfil(VET);
    const pet = buscarPetAtivo(id());
    const a: AtendimentoDb = {
      id: proximoId(db.atendimentos), petId: pet.id, veterinarioId: quem.id, tipo: corpo.tipo as TipoAtendimento, status: 'RASCUNHO',
      versao: 0, termoId: null, queixa: null, subjetivo: null, objetivo: null, pesoKg: null, temperatura: null, avaliacao: null,
      plano: null, proximosPassos: null, iniciadoEm: new Date().toISOString(), assinadoEm: null, crmvAssinatura: null,
      pacienteNome: null, pacienteDescricao: null, tutorNome: null,
      prescricoes: [], exames: [], adendos: [],
    };
    db.atendimentos.push(a);
    f.salvar();
    return f.json(201, atendimentoDto(a));
  }
  if (metodo === 'GET' && caminho === '/atendimentos/rascunhos') {
    const quem = f.exigirPerfil(VET);
    return f.json(200, db.atendimentos.filter((a) => a.status === 'RASCUNHO' && a.veterinarioId === quem.id)
      .sort((a, b) => b.iniciadoEm.localeCompare(a.iniciadoEm)).map(resumoDto));
  }
  if (rota('GET', /^\/atendimentos\/(\d+)$/)) return f.json(200, atendimentoDto(paraLer(id())));
  if (rota('PUT', /^\/atendimentos\/(\d+)$/)) {
    f.exigirLogin();
    const receita = Array.isArray(corpo.prescricoes) ? (corpo.prescricoes as Record<string, unknown>[]) : [];
    const exames = Array.isArray(corpo.exames) ? (corpo.exames as Record<string, unknown>[]) : [];
    const peso = numero(corpo.pesoKg);
    const temperatura = numero(corpo.temperatura);
    f.validar([
      ['versao', numero(corpo.versao) === null, 'versão do rascunho ausente: recarregue a página'],
      tamanho('queixa', corpo.queixa, 500), tamanho('proximosPassos', corpo.proximosPassos, 1000),
      ...['subjetivo', 'objetivo', 'avaliacao', 'plano'].map((c) => tamanho(c, corpo[c], 5000)),
      ['pesoKg', peso !== null && peso < 0.01, 'o peso precisa ser maior que zero'],
      ['pesoKg', peso !== null && (peso >= 1000 || !casas(peso, 2)), 'peso com no máximo 2 casas decimais'],
      ['temperatura', temperatura !== null && (temperatura < 30 || temperatura > 45), 'temperatura entre 30 e 45 °C'],
      ['temperatura', temperatura !== null && !casas(temperatura, 1), 'temperatura com no máximo 1 casa decimal'],
      ['prescricoes', receita.length > 20, 'no máximo 20 itens na receita'],
      ['exames', exames.length > 10, 'no máximo 10 exames'],
      ...receita.flatMap((r, i): [string, boolean, string][] => [
        [`prescricoes[${i}].produtoId`, r.produtoId == null, 'escolha o produto'],
        [`prescricoes[${i}].quantidade`, r.quantidade == null, 'informe a quantidade'],
        [`prescricoes[${i}].quantidade`, (numero(r.quantidade) ?? 1) <= 0, 'a quantidade precisa ser maior que zero'],
        [`prescricoes[${i}].quantidade`, (numero(r.quantidade) ?? 1) > 100_000, 'quantidade grande demais, confira'],
        [`prescricoes[${i}].posologia`, !texto(r.posologia), 'informe como usar (posologia)'],
      ]),
      ...exames.flatMap((e, i): [string, boolean, string][] => [
        [`exames[${i}].exameTipoId`, e.exameTipoId == null, 'escolha o exame'],
        [`exames[${i}].parceiroId`, e.parceiroId == null, 'escolha o parceiro'],
      ]),
    ]);
    const quem = f.exigirPerfil(VET);
    const a = paraEditar(id(), corpo.versao as number, quem.id);
    if (corpo.termoId != null) {
      const termo = db.termos.find((t) => t.id === corpo.termoId);
      if (!termo) throw f.erro(422, 'termo não encontrado');
      if (termo.petId !== a.petId) throw f.erro(422, 'o termo é de outro pet');
      if (db.atendimentos.some((x) => x.termoId === termo.id && x.id !== a.id)) {
        throw f.erro(422, 'este termo já foi usado em outro atendimento: registre um novo');
      }
    }
    const vistos = new Set<unknown>();
    for (const r of receita) {
      if (vistos.has(r.produtoId)) throw f.erro(422, 'o mesmo produto aparece duas vezes na receita: junte as quantidades');
      vistos.add(r.produtoId);
      const p = produto(r.produtoId as number);
      if (!p) throw f.erro(422, 'produto não encontrado');
      if (p.controlado && !texto(r.numeroNotificacao)) {
        throw f.erro(422, `o ${p.nome} é controlado: informe o número da notificação de receita (MAPA)`);
      }
    }
    for (const e of exames) {
      if (!EXAMES.some((x) => x.id === e.exameTipoId)) throw f.erro(422, 'exame não encontrado');
      if (!parceiro(e.parceiroId as number)?.ativo) throw f.erro(422, 'parceiro não encontrado');
    }
    Object.assign(a, {
      versao: a.versao + 1, termoId: (corpo.termoId as number | null | undefined) ?? null, queixa: vazio(corpo.queixa),
      subjetivo: vazio(corpo.subjetivo), objetivo: vazio(corpo.objetivo), pesoKg: peso, temperatura, avaliacao: vazio(corpo.avaliacao),
      plano: vazio(corpo.plano), proximosPassos: vazio(corpo.proximosPassos),
      prescricoes: receita.map((r) => ({ id: ++db.sequenciaClinica, produtoId: r.produtoId as number,
        produtoNome: produto(r.produtoId as number)?.nome ?? '', quantidade: r.quantidade as number, posologia: texto(r.posologia), numeroNotificacao: vazio(r.numeroNotificacao) })),
      exames: exames.map((e): PedidoExameDb => ({ id: ++db.sequenciaClinica, exameTipoId: e.exameTipoId as number,
        parceiroIndicadoId: e.parceiroId as number, valorCobrado: EXAMES.find((x) => x.id === e.exameTipoId)!.preco,
        status: 'A_CONFERIR', parceiroId: null, custo: null })),
    });
    f.salvar();
    return f.json(200, atendimentoDto(a));
  }
  if (rota('POST', /^\/atendimentos\/(\d+)\/assinar$/)) {
    f.exigirLogin();
    f.validar([['versao', numero(corpo.versao) === null, 'versão do rascunho ausente: recarregue a página']]);
    const quem = f.exigirPerfil(VET);
    const a = paraEditar(id(), corpo.versao as number, quem.id);
    if (a.tipo === 'CIRURGIA' || a.tipo === 'EUTANASIA') {
      const termo = db.termos.find((t) => t.id === a.termoId);
      if (!termo || termo.tipo !== a.tipo || termo.status !== 'ASSINADO') {
        throw f.erro(422, `${a.tipo.toLowerCase()} só com o termo de consentimento assinado pelo tutor`);
      }
    }
    if (!a.avaliacao || !a.plano) throw f.erro(422, 'preencha a avaliação e o plano antes de assinar');
    if (!a.proximosPassos) throw f.erro(422, 'preencha os próximos passos: é o que a próxima veterinária vai ler primeiro');
    const crmv = f.crmv(quem.id);
    if (!crmv) throw f.erro(422, 'sem CRMV não há assinatura: peça ao dono para completar seu cadastro');
    const paciente = petDto(petDe(a.petId));
    Object.assign(a, { pacienteNome: paciente.nome, tutorNome: removido(paciente.tutorId) && a.tutorNome ? a.tutorNome : paciente.tutor,
      pacienteDescricao: `${paciente.especie === 'CAO' ? 'cão' : 'gato'}, ${paciente.raca}`, status: 'ASSINADO', assinadoEm: new Date().toISOString(), crmvAssinatura: crmv, versao: a.versao + 1 });
    f.salvar();
    return f.json(200, atendimentoDto(a));
  }
  if (rota('POST', /^\/atendimentos\/(\d+)\/adendos$/)) {
    f.exigirLogin();
    f.validar([['texto', !texto(corpo.texto), 'escreva o adendo'], tamanho('texto', corpo.texto, 2000)]);
    const quem = f.exigirPerfil(VET);
    const a = buscarAtendimento(id());
    if (a.status === 'RASCUNHO') throw f.erro(422, 'rascunho se corrige editando: adendo é para atendimento assinado');
    const crmv = f.crmv(quem.id);
    if (!crmv) throw f.erro(422, 'sem CRMV não há assinatura: peça ao dono para completar seu cadastro');
    a.adendos.push({ id: proximoId(a.adendos), texto: texto(corpo.texto), autorId: quem.id, crmv, criadoEm: new Date().toISOString() });
    f.salvar();
    return f.json(201, atendimentoDto(a));
  }
  if (rota('GET', /^\/atendimentos\/(\d+)\/pdf$/)) {
    const retrato = paraLer(id());
    const a = atendimentoDto(retrato);
    if (a.status === 'RASCUNHO') throw f.erro(422, 'só atendimento assinado vira documento');
    return pdf(`Prontuário: atendimento #${a.id}`, [
      `Paciente: ${retrato.pacienteNome} (${retrato.pacienteDescricao})`, `Tutor: ${retrato.tutorNome}`,
      `Tipo: ${a.tipo.toLowerCase()}`, `Início: ${dataHora(a.iniciadoEm)}`,
      a.pesoKg === null ? null : `Peso: ${String(a.pesoKg).replace('.', ',')} kg`,
      a.temperatura === null ? null : `Temperatura: ${String(a.temperatura).replace('.', ',')} °C`,
      secao('Queixa', a.queixa), secao('S: subjetivo (relato do tutor)', a.subjetivo), secao('O: objetivo (exame físico)', a.objetivo),
      secao('A: avaliação', a.avaliacao), secao('P: plano', a.plano), secao('Próximos passos', a.proximosPassos),
      secao('Receita', a.prescricoes.map((r) => `• ${r.produto} (${r.quantidade} ${r.tipoVenda === 'GRANEL' ? 'g' : 'un.'}): ${r.posologia}`).join('\n')),
      secao('Exames pedidos', a.exames.map((e) => `• ${e.exame} · ${e.parceiroIndicado}`).join('\n')),
      ...a.adendos.map((x) => secao(`Adendo de ${dataHora(x.criadoEm)} · ${x.autora} (${x.crmv})`, x.texto)),
      assinatura(a.veterinaria, `${a.crmv} · assinado em ${dataHora(a.assinadoEm as string)}`),
    ]);
  }
  if (rota('GET', /^\/atendimentos\/(\d+)\/declaracao$/)) {
    f.exigirLogin();
    const a = buscarAtendimento(id());
    const pet = petDe(a.petId);
    f.posseCliente(pet.clienteId);
    if (removido(pet.clienteId) && f.quem?.perfil !== VET) throw f.erro(403, 'o cadastro foi removido: só a veterinária acessa os documentos');
    if (a.status === 'RASCUNHO' && f.quem?.perfil === 'CLIENTE') throw f.erro(404, 'atendimento não encontrado');
    if (a.status === 'RASCUNHO') throw f.erro(422, 'a declaração sai depois que o atendimento é assinado (é a hora da saída)');
    const hora = (iso: string) => new Date(iso).toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' });
    return pdf('Declaração de comparecimento', [
      `Declaramos, para os devidos fins, que ${a.tutorNome} esteve nesta clínica acompanhando o animal ${a.pacienteNome}`
      + ` no dia ${new Date(a.iniciadoEm).toLocaleDateString('pt-BR')}, das ${hora(a.iniciadoEm)} às ${hora(a.assinadoEm as string)}.`,
      assinatura(f.nomeUsuario(a.veterinarioId), a.crmvAssinatura ?? ''),
    ]);
  }

  // ---------- vacinas ----------
  if (rota('POST', /^\/pets\/(\d+)\/vacinas$/)) {
    f.exigirLogin();
    const tipo = corpo.tipo as TipoVacina;
    const aplicada = texto(corpo.aplicadaEm);
    f.validar([['tipo', !(tipo in VACINAS), 'escolha a vacina'], ['aplicadaEm', !aplicada, 'informe a data da aplicação'],
      tamanho('lote', corpo.lote, 40)]);
    const quem = f.exigirPerfil(VET);
    const pet = buscarPetAtivo(id());
    if (!VACINAS[tipo].especies.includes(pet.especie)) {
      throw f.erro(422, `a vacina ${VACINAS[tipo].nome} não é para ${pet.especie === 'CAO' ? 'cães' : 'gatos'}`);
    }
    if (aplicada > hojeIso()) throw f.erro(422, 'a data da aplicação não pode ser no futuro');
    if (aplicada < pet.dataNascimento) throw f.erro(422, 'a aplicação é anterior ao nascimento do pet, confira a data');
    const proxima = texto(corpo.proximaDose) || somarDias(aplicada, VACINAS[tipo].intervaloDias);
    if (proxima <= aplicada) throw f.erro(422, 'a próxima dose precisa ser depois da aplicação');
    const v: VacinaDb = { id: proximoId(db.vacinas), petId: pet.id, tipo, aplicadaEm: aplicada, proximaDose: proxima,
      lote: texto(corpo.lote).toUpperCase() || null, naLoja: corpo.naLoja !== false,
      registradoPor: quem.id, motivoAnulacao: null };
    db.vacinas.push(v);
    f.salvar();
    return f.json(201, vacinaDto(v));
  }
  if (rota('GET', /^\/pets\/(\d+)\/vacinas$/)) {
    f.exigirLogin();
    const pet = buscarPet(id());
    f.posseCliente(pet.clienteId);
    return f.json(200, vacinasDoPet(pet.id).filter((v) => !v.motivoAnulacao).map(vacinaDto));
  }
  if (rota('POST', /^\/vacinas\/(\d+)\/anular$/)) {
    f.exigirLogin();
    f.validar([['motivo', !texto(corpo.motivo), 'diga por que o registro está errado'], tamanho('motivo', corpo.motivo, 200)]);
    f.exigirPerfil(VET);
    const v = db.vacinas.find((x) => x.id === id());
    if (!v) throw f.erro(404, 'vacina não encontrada');
    if (v.motivoAnulacao) throw f.erro(409, 'este registro já foi anulado');
    v.motivoAnulacao = texto(corpo.motivo);
    f.salvar();
    return f.json(200, vacinaDto(v));
  }
  if (metodo === 'GET' && caminho === '/vacinas/proximas') {
    f.exigirPerfil('DONO', 'FUNCIONARIO', VET);
    const dias = Number(busca.get('dias') ?? 30);
    if (!Number.isInteger(dias)) throw f.erro(400, 'valor inválido para o parâmetro dias');
    if (dias < 1 || dias > 90) throw f.erro(422, 'escolha de 1 a 90 dias');
    const ate = somarDias(hojeIso(), dias);
    return f.json(200, db.vacinas
      .filter((v) => v.proximaDose && v.proximaDose <= ate && petDe(v.petId).ativo)
      .filter((v) => !db.atendimentos.some((a) => a.petId === v.petId && a.tipo === 'EUTANASIA' && a.status === 'ASSINADO'))
      // Só a dose vigente de cada grupo conta (os "not exists" da consulta da API).
      .filter(vigente)
      .sort((a, b) => (a.proximaDose as string).localeCompare(b.proximaDose as string) || a.id - b.id)
      .map((v) => {
        const pet = petDto(petDe(v.petId));
        return { vacinaId: v.id, petId: v.petId, pet: pet.nome, tutor: pet.tutor, tutorTelefone: pet.tutorTelefone, tipo: v.tipo,
          nome: VACINAS[v.tipo].nome, proximaDose: v.proximaDose, atrasada: (v.proximaDose as string) < hojeIso() };
      }));
  }

  // ---------- termos ----------
  const termoPdf = (pet: PetBase, responsavel: string, tipo: TipoTermo, procedimento: string, riscos: string | null, fim: (string | null)[]) => {
    const nome = { ANESTESIA: 'anestesia', CIRURGIA: 'cirurgia', EUTANASIA: 'eutanásia' }[tipo];
    return pdf(`Termo de consentimento: ${nome}`, [
      `Animal: ${pet.nome} (${petDto(pet).raca})`, `Responsável: ${responsavel}`, `Procedimento: ${procedimento}`,
      secao('Riscos explicados', riscos),
      secao('Declaração', 'Declaro que fui informado(a) sobre o procedimento, seus riscos e alternativas, '
        + 'tive a oportunidade de tirar minhas dúvidas e tomo minha decisão de forma livre.'), ...fim,
    ]);
  };
  if (rota('POST', /^\/pets\/(\d+)\/termos$/)) {
    f.exigirLogin();
    f.validar([
      ['tipo', !TIPOS_TERMO.includes(corpo.tipo as TipoTermo), 'escolha o tipo de termo'],
      ['procedimento', !texto(corpo.procedimento), 'descreva o procedimento'], tamanho('procedimento', corpo.procedimento, 200),
      ['riscos', !texto(corpo.riscos), 'descreva os riscos explicados ao tutor'], tamanho('riscos', corpo.riscos, 2000),
      ['status', corpo.status !== 'ASSINADO' && corpo.status !== 'RECUSADO', 'informe se o tutor assinou ou recusou'],
      ['responsavelNome', !texto(corpo.responsavelNome), 'informe quem assinou pelo pet'],
    ]);
    const quem = f.exigirPerfil(VET);
    const pet = buscarPetAtivo(id());
    const recusado = corpo.status === 'RECUSADO';
    if (recusado && (!texto(corpo.testemunha1) || !texto(corpo.testemunha2))) throw f.erro(422, 'na recusa, informe as duas testemunhas');
    const t: TermoDb = { id: proximoId(db.termos), petId: pet.id, tipo: corpo.tipo as TipoTermo, procedimento: texto(corpo.procedimento),
      riscos: texto(corpo.riscos), status: corpo.status as StatusTermo, responsavelNome: texto(corpo.responsavelNome),
      testemunha1: recusado ? texto(corpo.testemunha1) : null, testemunha2: recusado ? texto(corpo.testemunha2) : null,
      registradoPor: quem.id, registradoEm: new Date().toISOString() };
    db.termos.push(t);
    f.salvar();
    return f.json(201, termoDto(t));
  }
  if (metodo === 'GET' && caminho === '/termos') {
    f.exigirPerfil(VET);
    const termo = (busca.get('busca') ?? '').trim();
    return f.json(200, db.termos.filter((t) => combina(petDe(t.petId), termo)).sort((a, b) => b.id - a.id).slice(0, 50).map(termoDto));
  }
  if (metodo === 'GET' && caminho === '/termos/modelo') {
    f.exigirPerfil(VET);
    const pet = buscarPet(Number(busca.get('petId')));
    return termoPdf(pet, f.nomeCliente(pet.clienteId) ?? '', busca.get('tipo') as TipoTermo, (busca.get('procedimento') ?? '').trim() || '______________________________', null,
      [assinatura(f.nomeCliente(pet.clienteId) ?? '', 'responsável pelo animal')]);
  }
  if (rota('GET', /^\/termos\/(\d+)\/pdf$/)) {
    f.exigirPerfil(VET);
    const t = db.termos.find((x) => x.id === id());
    if (!t) throw f.erro(404, 'termo não encontrado');
    return termoPdf(petDe(t.petId), t.responsavelNome, t.tipo, t.procedimento, t.riscos, [
      `\nSituação: ${t.status === 'ASSINADO' ? 'assinado' : 'recusado'} pelo responsável`,
      `Registrado em: ${dataHora(t.registradoEm)} por ${f.nomeUsuario(t.registradoPor)}`,
      assinatura(t.responsavelNome, 'responsável pelo animal'),
      t.testemunha1 && assinatura(t.testemunha1, 'testemunha'), t.testemunha2 && assinatura(t.testemunha2, 'testemunha'),
    ]);
  }

  // ---------- exames terceirizados ----------
  const parceiroDto = (p: ParceiroDb) => ({ id: p.id, nome: p.nome, telefone: p.telefone });
  const examesAssinados = () => db.atendimentos.filter((a) => a.status === 'ASSINADO')
    .sort((a, b) => (b.assinadoEm as string).localeCompare(a.assinadoEm as string))
    .flatMap((a) => a.exames.map((e) => ({ a, e })));
  const margemDe = (e: PedidoExameDb) => (e.custo === null ? null : (centavos(e.valorCobrado) - centavos(e.custo)) / 100);
  const exameDto = ({ a, e }: { a: AtendimentoDb; e: PedidoExameDb }) => ({
    id: e.id, exame: EXAMES.find((x) => x.id === e.exameTipoId)?.nome ?? '', pet: petDe(a.petId).nome, data: a.assinadoEm, status: e.status,
    parceiroIndicadoId: e.parceiroIndicadoId, parceiroIndicado: parceiro(e.parceiroIndicadoId)?.nome ?? '',
    parceiro: parceiro(e.parceiroId)?.nome ?? null, valorCobrado: e.valorCobrado, custo: e.custo, margem: margemDe(e),
  });
  if (metodo === 'GET' && caminho === '/exames/tipos') {
    f.exigirPerfil('DONO', VET);
    return f.json(200, [...EXAMES].sort((a, b) => a.nome.localeCompare(b.nome)));
  }
  if (metodo === 'GET' && caminho === '/parceiros') {
    f.exigirPerfil('DONO', VET);
    return f.json(200, db.parceiros.filter((p) => p.ativo).sort((a, b) => a.nome.localeCompare(b.nome)).map(parceiroDto));
  }
  if (metodo === 'POST' && caminho === '/parceiros') {
    f.exigirLogin();
    const nome = texto(corpo.nome);
    f.validar([['nome', !nome, 'informe o nome do parceiro'], tamanho('nome', nome, 120),
      ['telefone', !!corpo.telefone && !/^\d{10,11}$/.test(String(corpo.telefone)), 'telefone com DDD, só números']]);
    f.exigirPerfil('DONO');
    if (db.parceiros.some((p) => p.nome.toLowerCase() === nome.toLowerCase())) throw f.erro(409, 'já existe um parceiro com esse nome');
    const p: ParceiroDb = { id: proximoId(db.parceiros), nome, telefone: vazio(corpo.telefone), ativo: true };
    db.parceiros.push(p);
    f.salvar();
    return f.json(201, parceiroDto(p));
  }
  if (metodo === 'GET' && caminho === '/exames') {
    f.exigirPerfil('DONO');
    const status = busca.get('status') ?? 'A_CONFERIR';
    return f.json(200, examesAssinados().filter(({ e }) => e.status === status).map(exameDto));
  }
  if (rota('POST', /^\/exames\/(\d+)\/conferir$/)) {
    f.exigirLogin();
    const custo = numero(corpo.custo);
    f.validar([['parceiroId', corpo.parceiroId == null, 'escolha o parceiro que fez o exame'],
      ['custo', custo === null, 'informe quanto o parceiro cobrou'], ['custo', custo !== null && custo < 0, 'o custo não pode ser negativo'],
      ['custo', custo !== null && !casas(custo, 2), 'valor com no máximo 2 casas decimais']]);
    f.exigirPerfil('DONO');
    const achado = examesAssinados().find(({ e }) => e.id === id());
    if (!achado) throw f.erro(404, 'exame não encontrado');
    if (!parceiro(corpo.parceiroId as number)?.ativo) throw f.erro(422, 'parceiro não encontrado');
    if (achado.e.status === 'CONFERIDO') throw f.erro(422, 'este exame já foi conferido');
    Object.assign(achado.e, { status: 'CONFERIDO', parceiroId: corpo.parceiroId, custo });
    f.salvar();
    return f.json(200, exameDto(achado));
  }
  if (metodo === 'GET' && caminho === '/exames/margem') {
    f.exigirPerfil('DONO');
    const de = busca.get('de') ?? '';
    const ate = busca.get('ate') ?? '';
    if (!de || !ate) throw f.erro(400, `parâmetro obrigatório ausente: ${de ? 'ate' : 'de'}`);
    if (ate < de) throw f.erro(422, 'a data final vem antes da inicial');
    if (somarDias(de, 366) < ate) throw f.erro(422, 'escolha um período de até 1 ano');
    const itens = examesAssinados().filter(({ a, e }) => {
      const dia = new Date(a.assinadoEm as string).toLocaleDateString('sv-SE');
      return e.status === 'CONFERIDO' && dia >= de && dia <= ate;
    });
    const soma = (lista: typeof itens) => {
      const cobrado = lista.reduce((s, { e }) => s + centavos(e.valorCobrado), 0);
      const custo = lista.reduce((s, { e }) => s + centavos(e.custo ?? 0), 0);
      return { quantidade: lista.length, cobrado: cobrado / 100, custo: custo / 100, margem: (cobrado - custo) / 100 };
    };
    const nomes = [...new Set(itens.map(({ e }) => parceiro(e.parceiroId)?.nome ?? ''))].sort((a, b) => a.localeCompare(b));
    return f.json(200, { de, ate, ...soma(itens),
      porParceiro: nomes.map((n) => ({ parceiro: n, ...soma(itens.filter(({ e }) => parceiro(e.parceiroId)?.nome === n)) })) });
  }

  // ---------- receitas no balcão ----------
  if (rota('GET', /^\/clientes\/(\d+)\/receitas$/)) {
    f.exigirPerfil('DONO', 'FUNCIONARIO');
    const clienteId = id();
    f.posseCliente(clienteId);
    if (removido(clienteId)) throw f.erro(404, 'cliente não encontrado');
    return f.json(200, db.atendimentos
      .filter((a) => a.status === 'ASSINADO' && petDe(a.petId).clienteId === clienteId && (a.assinadoEm as string) >= haDias(DIAS_RECEITA))
      .sort((a, b) => (b.assinadoEm as string).localeCompare(a.assinadoEm as string))
      .flatMap((a) => a.prescricoes.map((r) => {
        const p = produto(r.produtoId) as ProdutoDb;
        return { prescricaoItemId: r.id, petId: a.petId, pet: petDe(a.petId).nome, produtoId: p.id, produto: r.produtoNome, tipoVenda: p.tipoVenda,
          preco: p.preco, controlado: p.controlado, quantidade: r.quantidade, posologia: r.posologia, numeroNotificacao: r.numeroNotificacao,
          veterinaria: f.nomeUsuario(a.veterinarioId), emitidaEm: a.assinadoEm, vendida: jaVendida(db, r.id) };
      })));
  }

  return null;
}
