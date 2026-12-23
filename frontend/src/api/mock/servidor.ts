/**
 * Servidor mock da demo pública. Implementa as MESMAS rotas, status e mensagens da API Spring,
 * guardando os dados no localStorage do navegador. Toda mudança de contrato na API deve ser
 * replicada aqui (regra do CLAUDE.md).
 */
import { cpfValido } from '../../utils/cpf';
import type { Endereco, Especie, Perfil, Sexo } from '../tipos';
import { rotearBalcao, semearBalcao, type BalcaoDb } from './balcao';
import { rotearClinica, semearClinica, type ClinicaDb } from './clinica';
import { rotearCatalogo, semearEstoque, type EstoqueDb } from './catalogo';
import { CONTAS_DEMO, LOJA, RACAS, SENHA_DEMO } from './dados';
import { limparImagensMock } from './imagens';
import { rotearPedidos, saldoCredito, semearPedidos, type PedidosDb } from './pedidos';
import { rotearRetencao, semearMovimento, semearRetencao, type RetencaoDb } from './retencao';

interface UsuarioDb { id: number; nome: string; email: string; senhaHash: string; perfil: Perfil; crmv: string | null; ativo: boolean; credencialVersao: number }
interface ClienteDb {
  id: number; usuarioId: number | null; nome: string; cpf: string; telefone: string; email: string | null;
  endereco: Endereco; consentimentoWhatsapp: boolean; consentimentoEm: string | null;
  /** Preenchido quando o cadastro foi removido (LGPD). CPF, telefone e endereço ficam vazios. */
  anonimizadoEm?: string;
}
interface PetDb {
  id: number; clienteId: number; nome: string; especie: Especie; racaId: number; sexo: Sexo;
  dataNascimento: string; castrado: boolean; ativo: boolean;
}
interface Banco extends EstoqueDb, BalcaoDb, PedidosDb, ClinicaDb, RetencaoDb {
  usuarios: UsuarioDb[]; clientes: ClienteDb[]; pets: PetDb[];
  tentativas: Record<string, { falhas: number; bloqueadoAte: number | null }>;
}

// v7: a Fase 7 pôs a versão da credencial no token. Trocar a chave faz quem tinha a versão anterior começar do zero.
const CHAVE_BANCO = 'petvet_mock_db_v7';
const MAX_TENTATIVAS = 5;
const BLOQUEIO_MS = 15 * 60 * 1000;

type Corpo = Record<string, unknown>;

class ErroHttp extends Error {
  readonly status: number;
  constructor(status: number, mensagem: string) {
    super(mensagem);
    this.status = status;
  }
}

async function hash(senha: string): Promise<string> {
  const bytes = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(senha));
  return Array.from(new Uint8Array(bytes), (b) => b.toString(16).padStart(2, '0')).join('');
}

async function semear(): Promise<Banco> {
  const senhaHash = await hash(SENHA_DEMO);
  const usuarios: UsuarioDb[] = CONTAS_DEMO.map((c, i) => ({
    id: i + 1, nome: c.nome, email: c.email, senhaHash, perfil: c.perfil,
    crmv: c.perfil === 'VETERINARIO' ? 'CRMV-SP 00000' : null, ativo: true, credencialVersao: 0,
  }));
  const endereco = (numero: string, complemento: string | null = null): Endereco => ({
    cep: '05815000', logradouro: 'Rua José Barros Magaldi', numero, complemento,
    bairro: 'Jardim São João', cidade: 'São Paulo', uf: 'SP',
  });
  const antes = new Date(Date.now() - 120 * 86_400_000).toISOString();
  const db: Banco = {
    usuarios,
    clientes: [
      { id: 1, usuarioId: 1, nome: 'Ana Souza', cpf: '12345678909', telefone: '11900000001', email: 'ana@petvetfarma.dev',
        endereco: endereco('120'), consentimentoWhatsapp: true, consentimentoEm: new Date().toISOString() },
      { id: 2, usuarioId: null, nome: 'Carlos Lima', cpf: '52998224725', telefone: '11900000002', email: null,
        endereco: endereco('300', 'casa 2'), consentimentoWhatsapp: false, consentimentoEm: null },
      { id: 3, usuarioId: null, nome: 'Marina Costa', cpf: '70000000159', telefone: '11900000003', email: null,
        endereco: endereco('41'), consentimentoWhatsapp: true, consentimentoEm: antes },
      { id: 4, usuarioId: null, nome: 'Rafael Dias', cpf: '70000000230', telefone: '11900000004', email: null,
        endereco: endereco('77'), consentimentoWhatsapp: true, consentimentoEm: antes },
      { id: 5, usuarioId: null, nome: 'João Pedro Alves', cpf: '70000000310', telefone: '11900000005', email: null,
        endereco: endereco('215'), consentimentoWhatsapp: false, consentimentoEm: null },
    ],
    pets: [
      { id: 1, clienteId: 1, nome: 'Thor', especie: 'CAO', racaId: 13, sexo: 'MACHO', dataNascimento: '2021-03-10', castrado: true, ativo: true },
      { id: 2, clienteId: 1, nome: 'Mia', especie: 'GATO', racaId: 26, sexo: 'FEMEA', dataNascimento: '2023-08-02', castrado: false, ativo: true },
      { id: 3, clienteId: 2, nome: 'Pipoca', especie: 'CAO', racaId: 23, sexo: 'FEMEA', dataNascimento: '2019-11-20', castrado: true, ativo: true },
    ],
    tentativas: {},
    ...semearEstoque(),
    ...semearBalcao(),
    ...semearPedidos(),
    ...semearClinica(),
    ...semearRetencao(),
  };
  semearMovimento(db);
  return db;
}

let banco: Banco | null = null;

async function abrir(): Promise<Banco> {
  if (banco) return banco;
  try {
    const salvo = localStorage.getItem(CHAVE_BANCO);
    if (salvo) banco = JSON.parse(salvo) as Banco;
  } catch {
    banco = null;
  }
  banco ??= await semear();
  return banco;
}

function salvar(): void {
  try {
    localStorage.setItem(CHAVE_BANCO, JSON.stringify(banco));
  } catch {
    // sem localStorage: a demo funciona, só não lembra entre recarregamentos
  }
}

/** Só para os testes: volta ao estado inicial. */
export function reiniciarMock(): void {
  banco = null;
  limparImagensMock();
  try {
    localStorage.removeItem(CHAVE_BANCO);
  } catch {
    // ignorado
  }
}

const proximoId = (lista: { id: number }[]) => lista.reduce((max, x) => Math.max(max, x.id), 0) + 1;
const digitos = (v: unknown) => String(v ?? '').replace(/\D/g, '');
const texto = (v: unknown) => (typeof v === 'string' ? v.trim() : '');

// ---------- respostas ----------

function json(status: number, corpo?: unknown, cabecalhos: Record<string, string> = {}): Response {
  return new Response(corpo === undefined ? null : JSON.stringify(corpo), {
    status,
    headers: { 'Content-Type': 'application/json', ...cabecalhos },
  });
}

function erro(status: number, mensagem: string, caminho: string, cabecalhos: Record<string, string> = {}): Response {
  return json(status, { timestamp: new Date().toISOString(), status, mensagem, caminho }, cabecalhos);
}

// ---------- validação (mesmas mensagens do Bean Validation em pt_BR) ----------

type Regras = [campo: string, falhou: boolean, mensagem: string][];

function validar(regras: Regras): void {
  const erros = regras.filter(([, falhou]) => falhou).map(([campo, , msg]) => `${campo}: ${msg}`).sort();
  if (erros.length) throw new ErroHttp(400, erros.join('; '));
}

const BRANCO = 'não deve estar em branco';
const EMAIL_RUIM = 'deve ser um endereço de e-mail bem formado';
const emailValido = (v: string) => /^[^@\s]+@[^@\s]+$/.test(v);
const telefoneValido = (v: unknown) => /^\(?\d{2}\)?\s?\d{4,5}-?\d{4}$/.test(texto(v));

function regrasEndereco(e: Partial<Endereco> | undefined): Regras {
  if (!e) return [['endereco', true, 'não deve ser nulo']];
  return [
    ['endereco.cep', !/^\d{5}-?\d{3}$/.test(texto(e.cep)), texto(e.cep) ? 'cep inválido' : BRANCO],
    ['endereco.logradouro', !texto(e.logradouro), BRANCO],
    ['endereco.numero', !texto(e.numero), BRANCO],
    ['endereco.bairro', !texto(e.bairro), BRANCO],
    ['endereco.cidade', !texto(e.cidade), BRANCO],
    ['endereco.uf', !/^[A-Za-z]{2}$/.test(texto(e.uf)), texto(e.uf) ? 'uf inválida' : BRANCO],
  ];
}

function normalizarEndereco(e: Endereco): Endereco {
  return {
    cep: digitos(e.cep), logradouro: texto(e.logradouro), numero: texto(e.numero),
    complemento: texto(e.complemento) || null, bairro: texto(e.bairro), cidade: texto(e.cidade),
    uf: texto(e.uf).toUpperCase(),
  };
}

// ---------- conversões para os DTOs ----------

function usuarioDto(db: Banco, u: UsuarioDb) {
  const clienteId = u.perfil === 'CLIENTE' ? db.clientes.find((c) => c.usuarioId === u.id)?.id ?? null : null;
  return { id: u.id, nome: u.nome, email: u.email, perfil: u.perfil, crmv: u.crmv, ativo: u.ativo, clienteId };
}

function clienteDto(c: ClienteDb) {
  return {
    id: c.id, nome: c.nome, cpf: c.cpf, telefone: c.telefone, email: c.email, endereco: c.endereco,
    consentimentoWhatsapp: c.consentimentoWhatsapp, consentimentoEm: c.consentimentoEm, temConta: c.usuarioId !== null,
  };
}

function petDto(p: PetDb) {
  return {
    id: p.id, clienteId: p.clienteId, nome: p.nome, especie: p.especie, raca: RACAS.find((r) => r.id === p.racaId),
    sexo: p.sexo, dataNascimento: p.dataNascimento, castrado: p.castrado,
  };
}

// ---------- regras ----------

function logado(db: Banco, cabecalhos: Headers): UsuarioDb | null {
  const token = cabecalhos.get('Authorization')?.replace('Bearer ', '') ?? '';
  const [, id, versao] = token.split('.').map(Number);
  return db.usuarios.find((u) => u.id === id && u.ativo && u.credencialVersao === versao) ?? null;
}

/** Como na API, o token leva a versão da credencial: trocar a senha invalida os anteriores. */
const gerarToken = (u: UsuarioDb) => `mock.${u.id}.${u.credencialVersao}`;

const ehEquipe = (u: UsuarioDb) => u.perfil !== 'CLIENTE';

/** Igual ao @Senha da API: 8 caracteres a 72 bytes (limite do BCrypt; "ç" ocupa 2 bytes). */
const SENHA_RUIM = 'a senha precisa ter de 8 a 72 caracteres (letras com acento contam 2)';
const senhaValida = (senha: string) => senha.length >= 8 && new TextEncoder().encode(senha).length <= 72;

function exigirLogin(u: UsuarioDb | null): UsuarioDb {
  if (!u) throw new ErroHttp(401, 'autenticação necessária');
  return u;
}

function exigirPerfil(u: UsuarioDb | null, ...perfis: Perfil[]): UsuarioDb {
  const quem = exigirLogin(u);
  if (!perfis.includes(quem.perfil)) throw new ErroHttp(403, 'acesso negado');
  return quem;
}

function clienteComPermissao(db: Banco, u: UsuarioDb | null, id: number): ClienteDb {
  const quem = exigirLogin(u);
  const cliente = db.clientes.find((c) => c.id === id);
  if (!cliente) throw new ErroHttp(404, 'cliente não encontrado');
  if (!ehEquipe(quem) && cliente.usuarioId !== quem.id) {
    throw new ErroHttp(403, 'você só pode acessar os seus próprios dados');
  }
  return cliente;
}

function clienteAtivoComPermissao(db: Banco, u: UsuarioDb | null, id: number): ClienteDb {
  const cliente = clienteComPermissao(db, u, id);
  if (cliente.anonimizadoEm) throw new ErroHttp(404, 'cliente não encontrado');
  return cliente;
}

/** Conta a tentativa de senha por email, como o LoginTentativasService (aqui não há IP: o mock é um navegador só). */
function exigirDesbloqueado(db: Banco, email: string): void {
  const ate = db.tentativas[email]?.bloqueadoAte;
  if (!ate || Date.now() >= ate) return;
  const segundos = Math.ceil((ate - Date.now()) / 1000);
  throw Object.assign(new ErroHttp(429, `muitas tentativas de login, tente novamente em ${Math.max(1, Math.ceil(segundos / 60))} minuto(s)`), { segundos });
}

function senhaErrou(db: Banco, email: string): void {
  const registro = db.tentativas[email];
  const falhas = (registro && !registro.bloqueadoAte ? registro.falhas : 0) + 1;
  db.tentativas[email] = { falhas, bloqueadoAte: falhas >= MAX_TENTATIVAS ? Date.now() + BLOQUEIO_MS : null };
  salvar();
}

/** Ações sensíveis pedem a senha de novo (ConferenciaDeSenhaService): 422, porque a sessão continua válida. */
async function conferirSenha(db: Banco, quem: UsuarioDb, senha: unknown): Promise<void> {
  exigirDesbloqueado(db, quem.email);
  if (quem.senhaHash !== (await hash(String(senha)))) {
    senhaErrou(db, quem.email);
    throw new ErroHttp(422, 'senha incorreta');
  }
  delete db.tentativas[quem.email];
}

const PEDIDO_ANDANDO = ['RECEBIDO', 'SEPARANDO', 'SAIU_PARA_ENTREGA', 'RESERVADO'];

/** Mesmas regras e mesma limpeza do AnonimizacaoService. */
function anonimizar(db: Banco, cliente: ClienteDb): void {
  if (db.pedidos.some((p) => p.clienteId === cliente.id && PEDIDO_ANDANDO.includes(p.status))) {
    throw new ErroHttp(422, 'há pedido ou reserva em andamento: conclua ou cancele antes de excluir o cadastro');
  }
  const pets = db.pets.filter((p) => p.clienteId === cliente.id);
  // O rascunho guarda o nome do tutor, que é parte do prontuário; a versão sobe para a tela da veterinária recarregar.
  db.atendimentos.filter((a) => a.status === 'RASCUNHO' && pets.some((p) => p.id === a.petId))
    .forEach((a) => { a.tutorNome = cliente.nome; a.versao++; });
  const conta = db.usuarios.find((u) => u.id === cliente.usuarioId);
  const nome = 'Cadastro removido';
  Object.assign(cliente, {
    usuarioId: null, nome, cpf: '', telefone: '', email: null, consentimentoWhatsapp: false, consentimentoEm: null,
    endereco: { cep: '', logradouro: '', numero: '', complemento: null, bairro: '', cidade: '', uf: '' }, anonimizadoEm: new Date().toISOString(),
  });
  if (conta) {
    Object.assign(conta, { nome, email: `removido-${crypto.randomUUID()}@anonimizado.invalid`, senhaHash: '!', ativo: false, credencialVersao: conta.credencialVersao + 1 });
    db.notificacoes = db.notificacoes.filter((n) => n.usuarioId !== conta.id);
  }
  pets.forEach((p) => { p.ativo = false; });
  db.pedidos.filter((p) => p.clienteId === cliente.id && p.enderecoEntrega).forEach((p) => { p.enderecoEntrega = 'endereço removido'; });
  db.mensagens.filter((m) => m.clienteId === cliente.id).forEach((m) => {
    m.texto = 'texto removido';
    if (m.status === 'PENDENTE') Object.assign(m, { status: 'CANCELADA', motivo: 'o cadastro foi removido' });
  });
}

function petComPermissao(db: Banco, u: UsuarioDb | null, id: number): PetDb {
  exigirLogin(u);
  const pet = db.pets.find((p) => p.id === id && p.ativo);
  if (!pet) throw new ErroHttp(404, 'pet não encontrado');
  clienteComPermissao(db, u, pet.clienteId);
  return pet;
}

/** Mesma ordem da API: 1) @Valid do corpo (400), 2) posse (403/404), 3) regras do service (422). */
function validarCorpoPet(corpo: Corpo) {
  const hoje = new Date().toISOString().slice(0, 10);
  const nascimento = texto(corpo.dataNascimento);
  validar([
    ['nome', !texto(corpo.nome), BRANCO],
    ['racaId', corpo.racaId == null, 'não deve ser nulo'],
    ['sexo', !corpo.sexo, 'não deve ser nulo'],
    ['dataNascimento', !nascimento, 'não deve ser nulo'],
    ['dataNascimento', !!nascimento && nascimento > hoje, 'a data de nascimento não pode ser no futuro'],
  ]);
}

function regrasPet(corpo: Corpo) {
  const nascimento = texto(corpo.dataNascimento);
  const raca = RACAS.find((r) => r.id === Number(corpo.racaId));
  if (!raca) throw new ErroHttp(422, 'raça não encontrada');
  const limite = new Date();
  limite.setFullYear(limite.getFullYear() - 35);
  if (nascimento < limite.toISOString().slice(0, 10)) {
    throw new ErroHttp(422, 'a data de nascimento é antiga demais, confira o ano');
  }
  return raca;
}

function consentimento(atual: ClienteDb | null, consentiu: boolean): Pick<ClienteDb, 'consentimentoWhatsapp' | 'consentimentoEm'> {
  if (!consentiu) return { consentimentoWhatsapp: false, consentimentoEm: null };
  return { consentimentoWhatsapp: true, consentimentoEm: atual?.consentimentoEm ?? new Date().toISOString() };
}

// ---------- rotas ----------

async function rotear(db: Banco, metodo: string, caminho: string, busca: URLSearchParams, corpo: Corpo, cab: Headers,
  arquivo: File | null): Promise<Response> {
  const quem = logado(db, cab);
  let m: RegExpMatchArray | null;

  if (caminho === '/loja' && metodo === 'GET') return json(200, LOJA);

  if (caminho === '/racas' && metodo === 'GET') {
    const especie = busca.get('especie');
    if (especie === null) throw new ErroHttp(400, 'parâmetro obrigatório ausente: especie');
    if (especie !== 'CAO' && especie !== 'GATO') throw new ErroHttp(400, 'valor inválido para o parâmetro especie');
    return json(200, RACAS.filter((r) => r.especie === especie).sort((a, b) => a.nome.localeCompare(b.nome)));
  }

  if (caminho === '/auth/login' && metodo === 'POST') {
    validar([
      ['email', !texto(corpo.email), BRANCO], ['email', !!texto(corpo.email) && !emailValido(texto(corpo.email)), EMAIL_RUIM],
      ['senha', !texto(corpo.senha), BRANCO],
    ]);
    const email = texto(corpo.email).toLowerCase();
    exigirDesbloqueado(db, email);
    const usuario = db.usuarios.find((u) => u.email === email);
    if (!usuario || usuario.senhaHash !== (await hash(String(corpo.senha))) || !usuario.ativo) {
      senhaErrou(db, email);
      throw new ErroHttp(401, 'email ou senha inválidos');
    }
    delete db.tentativas[email];
    salvar();
    return json(200, { token: gerarToken(usuario), usuario: usuarioDto(db, usuario) });
  }

  if (caminho === '/auth/cadastro' && metodo === 'POST') {
    const email = texto(corpo.email).toLowerCase();
    const senha = String(corpo.senha ?? '');
    validar([
      ['nome', !texto(corpo.nome), BRANCO],
      ['email', !email, BRANCO], ['email', !!email && !emailValido(email), EMAIL_RUIM],
      ['senha', !senha, BRANCO], ['senha', !!senha && !senhaValida(senha), SENHA_RUIM],
      ['cpf', !texto(corpo.cpf), BRANCO], ['cpf', !!texto(corpo.cpf) && !cpfValido(texto(corpo.cpf)), 'cpf inválido'],
      ['telefone', !texto(corpo.telefone), BRANCO], ['telefone', !!texto(corpo.telefone) && !telefoneValido(corpo.telefone), 'telefone inválido'],
      ...regrasEndereco(corpo.endereco as Endereco),
    ]);
    if (db.usuarios.some((u) => u.email === email)) throw new ErroHttp(409, 'email já cadastrado');
    const cpf = digitos(corpo.cpf);
    if (db.clientes.some((c) => c.cpf === cpf)) throw new ErroHttp(409, 'cpf já cadastrado na loja, peça no balcão para ativar sua conta');
    const usuario: UsuarioDb = { id: proximoId(db.usuarios), nome: texto(corpo.nome), email, senhaHash: await hash(senha), perfil: 'CLIENTE', crmv: null, ativo: true, credencialVersao: 0 };
    db.usuarios.push(usuario);
    db.clientes.push({
      id: proximoId(db.clientes), usuarioId: usuario.id, nome: usuario.nome, cpf, telefone: digitos(corpo.telefone), email,
      endereco: normalizarEndereco(corpo.endereco as Endereco), ...consentimento(null, corpo.consentimentoWhatsapp === true),
    });
    salvar();
    return json(201, { token: gerarToken(usuario), usuario: usuarioDto(db, usuario) });
  }

  if (caminho === '/auth/senha' && metodo === 'PUT') {
    const usuario = exigirLogin(quem);
    const nova = String(corpo.novaSenha ?? '');
    validar([
      ['senhaAtual', !texto(corpo.senhaAtual), BRANCO],
      ['novaSenha', !nova.trim(), BRANCO], ['novaSenha', !!nova && !senhaValida(nova), SENHA_RUIM],
    ]);
    await conferirSenha(db, usuario, corpo.senhaAtual);
    if (nova === corpo.senhaAtual) throw new ErroHttp(422, 'a nova senha precisa ser diferente da atual');
    usuario.senhaHash = await hash(nova);
    usuario.credencialVersao++;
    salvar();
    return json(200, { token: gerarToken(usuario), usuario: usuarioDto(db, usuario) });
  }

  if (caminho === '/auth/eu' && metodo === 'GET') return json(200, usuarioDto(db, exigirLogin(quem)));

  if (caminho === '/equipe' && metodo === 'GET') {
    exigirPerfil(quem, 'DONO');
    return json(200, db.usuarios.filter(ehEquipe).sort((a, b) => a.nome.localeCompare(b.nome)).map((u) => usuarioDto(db, u)));
  }

  if (caminho === '/equipe' && metodo === 'POST') {
    exigirPerfil(quem, 'DONO');
    const email = texto(corpo.email).toLowerCase();
    const senha = String(corpo.senha ?? '');
    validar([
      ['nome', !texto(corpo.nome), BRANCO],
      ['email', !email, BRANCO], ['email', !!email && !emailValido(email), EMAIL_RUIM],
      ['senha', !senha, BRANCO], ['senha', !!senha && !senhaValida(senha), SENHA_RUIM],
      ['perfil', !corpo.perfil, 'não deve ser nulo'],
    ]);
    const perfil = corpo.perfil as Perfil;
    if (perfil === 'CLIENTE') throw new ErroHttp(422, 'cliente se cadastra pelo app ou pelo balcão, não pela equipe');
    const crmv = texto(corpo.crmv) || null;
    if (perfil === 'VETERINARIO' && !crmv) throw new ErroHttp(422, 'crmv é obrigatório para veterinário');
    if (db.usuarios.some((u) => u.email === email)) throw new ErroHttp(409, 'email já cadastrado');
    const usuario: UsuarioDb = { id: proximoId(db.usuarios), nome: texto(corpo.nome), email, senhaHash: await hash(senha), perfil, crmv: perfil === 'VETERINARIO' ? crmv : null, ativo: true, credencialVersao: 0 };
    db.usuarios.push(usuario);
    salvar();
    return json(201, usuarioDto(db, usuario));
  }

  if ((m = caminho.match(/^\/equipe\/(\d+)\/ativo$/)) && metodo === 'PATCH') {
    const dono = exigirPerfil(quem, 'DONO');
    if (typeof corpo.ativo !== 'boolean') validar([['ativo', true, 'não deve ser nulo']]);
    const id = Number(m[1]);
    if (id === dono.id) throw new ErroHttp(422, 'você não pode desativar a própria conta');
    const membro = db.usuarios.find((u) => u.id === id && ehEquipe(u));
    if (!membro) throw new ErroHttp(404, 'membro da equipe não encontrado');
    if (membro.ativo && corpo.ativo === false) membro.credencialVersao++;
    membro.ativo = corpo.ativo as boolean;
    salvar();
    return json(200, usuarioDto(db, membro));
  }

  if (caminho === '/clientes' && metodo === 'GET') {
    exigirPerfil(quem, 'DONO', 'FUNCIONARIO', 'VETERINARIO');
    const termo = (busca.get('busca') ?? '').trim();
    const soDigitos = digitos(termo);
    const pareceCpf = soDigitos.length > 0 && /^[\d.\-\s]+$/.test(termo);
    const achados = pareceCpf
      ? soDigitos.length < 3 ? [] : db.clientes.filter((c) => c.cpf.startsWith(soDigitos))
      : termo.length < 2 ? [] : db.clientes.filter((c) => !c.anonimizadoEm && c.nome.toLowerCase().includes(termo.toLowerCase()));
    return json(200, achados.sort((a, b) => a.nome.localeCompare(b.nome)).slice(0, 20)
      .map((c) => ({ id: c.id, nome: c.nome, cpf: c.cpf, telefone: c.telefone })));
  }

  if (caminho === '/clientes' && metodo === 'POST') {
    exigirPerfil(quem, 'DONO', 'FUNCIONARIO', 'VETERINARIO');
    const email = texto(corpo.email).toLowerCase();
    validar([
      ['nome', !texto(corpo.nome), BRANCO],
      ['cpf', !texto(corpo.cpf), BRANCO], ['cpf', !!texto(corpo.cpf) && !cpfValido(texto(corpo.cpf)), 'cpf inválido'],
      ['telefone', !texto(corpo.telefone), BRANCO], ['telefone', !!texto(corpo.telefone) && !telefoneValido(corpo.telefone), 'telefone inválido'],
      ['email', !!email && !emailValido(email), EMAIL_RUIM],
      ...regrasEndereco(corpo.endereco as Endereco),
    ]);
    const cpf = digitos(corpo.cpf);
    if (db.clientes.some((c) => c.cpf === cpf)) throw new ErroHttp(409, 'cpf já cadastrado');
    const cliente: ClienteDb = {
      id: proximoId(db.clientes), usuarioId: null, nome: texto(corpo.nome), cpf, telefone: digitos(corpo.telefone),
      email: email || null, endereco: normalizarEndereco(corpo.endereco as Endereco),
      ...consentimento(null, corpo.consentimentoWhatsapp === true),
    };
    db.clientes.push(cliente);
    salvar();
    return json(201, clienteDto(cliente));
  }

  if ((m = caminho.match(/^\/clientes\/(\d+)$/))) {
    const email = texto(corpo.email).toLowerCase();
    if (metodo === 'PUT') {
      validar([
        ['nome', !texto(corpo.nome), BRANCO],
        ['telefone', !texto(corpo.telefone), BRANCO], ['telefone', !!texto(corpo.telefone) && !telefoneValido(corpo.telefone), 'telefone inválido'],
        ['email', !!email && !emailValido(email), EMAIL_RUIM],
        ...regrasEndereco(corpo.endereco as Endereco),
      ]);
    }
    const cliente = clienteAtivoComPermissao(db, quem, Number(m[1]));
    if (metodo === 'GET') return json(200, clienteDto(cliente));
    if (metodo === 'PUT') {
      Object.assign(cliente, {
        nome: texto(corpo.nome), telefone: digitos(corpo.telefone), email: email || null,
        endereco: normalizarEndereco(corpo.endereco as Endereco), ...consentimento(cliente, corpo.consentimentoWhatsapp === true),
      });
      salvar();
      return json(200, clienteDto(cliente));
    }
  }

  if ((m = caminho.match(/^\/clientes\/(\d+)\/anonimizacao$/)) && metodo === 'GET') {
    const cliente = clienteAtivoComPermissao(db, exigirPerfil(quem, 'DONO', 'CLIENTE'), Number(m[1]));
    return json(200, { creditoPerdido: saldoCredito(db, cliente.id) });
  }

  if ((m = caminho.match(/^\/clientes\/(\d+)\/anonimizacao$/)) && metodo === 'POST') {
    exigirLogin(quem);
    validar([['senha', !texto(corpo.senha), BRANCO]]);
    const usuario = exigirPerfil(quem, 'DONO', 'CLIENTE');
    const cliente = clienteAtivoComPermissao(db, usuario, Number(m[1]));
    await conferirSenha(db, usuario, corpo.senha);
    anonimizar(db, cliente);
    salvar();
    return json(204);
  }

  if ((m = caminho.match(/^\/clientes\/(\d+)\/pets$/))) {
    if (metodo === 'POST') validarCorpoPet(corpo);
    const cliente = clienteAtivoComPermissao(db, quem, Number(m[1]));
    if (metodo === 'GET') {
      return json(200, db.pets.filter((p) => p.clienteId === cliente.id && p.ativo).sort((a, b) => a.nome.localeCompare(b.nome)).map(petDto));
    }
    if (metodo === 'POST') {
      const raca = regrasPet(corpo);
      const pet: PetDb = {
        id: proximoId(db.pets), clienteId: cliente.id, nome: texto(corpo.nome), especie: raca.especie, racaId: raca.id,
        sexo: corpo.sexo as Sexo, dataNascimento: texto(corpo.dataNascimento), castrado: corpo.castrado === true, ativo: true,
      };
      db.pets.push(pet);
      salvar();
      return json(201, petDto(pet));
    }
  }

  if ((m = caminho.match(/^\/pets\/(\d+)$/))) {
    if (metodo === 'PUT') validarCorpoPet(corpo);
    const pet = petComPermissao(db, quem, Number(m[1]));
    if (metodo === 'GET') return json(200, petDto(pet));
    if (metodo === 'PUT') {
      const raca = regrasPet(corpo);
      if (raca.especie !== pet.especie) throw new ErroHttp(422, 'a raça precisa ser da mesma espécie do pet');
      Object.assign(pet, { nome: texto(corpo.nome), racaId: raca.id, sexo: corpo.sexo, dataNascimento: texto(corpo.dataNascimento), castrado: corpo.castrado === true });
      salvar();
      return json(200, petDto(pet));
    }
    if (metodo === 'DELETE') {
      pet.ativo = false;
      salvar();
      return json(204);
    }
  }

  const catalogo = await rotearCatalogo(db, metodo, caminho, busca, corpo, arquivo, {
    erro: (status, mensagem) => new ErroHttp(status, mensagem),
    json,
    validar,
    exigirLogin: () => exigirLogin(quem),
    exigirPerfil: (...perfis) => exigirPerfil(quem, ...perfis),
    quem,
    nomeUsuario: (id) => db.usuarios.find((u) => u.id === id)?.nome ?? '',
    salvar,
  });
  if (catalogo) return catalogo;

  const balcao = await rotearBalcao(db, metodo, caminho, corpo as Record<string, unknown>, {
    erro: (status, mensagem) => new ErroHttp(status, mensagem),
    json,
    validar,
    exigirLogin: () => exigirLogin(quem),
    exigirPerfil: (...perfis) => exigirPerfil(quem, ...perfis),
    quem,
    nomeUsuario: (id) => db.usuarios.find((u) => u.id === id)?.nome ?? '',
    nomeCliente: (id) => db.clientes.find((c) => c.id === id)?.nome ?? null,
    clienteRemovido: (id) => db.clientes.some((c) => c.id === id && c.anonimizadoEm),
    salvar,
  });
  if (balcao) return balcao;

  const pedidos = await rotearPedidos(db, metodo, caminho, busca, corpo as Record<string, unknown>, {
    erro: (status, mensagem) => new ErroHttp(status, mensagem),
    json,
    validar,
    exigirLogin: () => exigirLogin(quem),
    exigirPerfil: (...perfis) => exigirPerfil(quem, ...perfis),
    quem,
    nomeUsuario: (id) => db.usuarios.find((u) => u.id === id)?.nome ?? '',
    nomeCliente: (id) => db.clientes.find((c) => c.id === id)?.nome ?? null,
    salvar,
  });
  if (pedidos) return pedidos;

  const clinica = await rotearClinica(db, metodo, caminho, busca, corpo as Record<string, unknown>, {
    erro: (status, mensagem) => new ErroHttp(status, mensagem),
    json,
    validar,
    exigirLogin: () => exigirLogin(quem),
    exigirPerfil: (...perfis) => exigirPerfil(quem, ...perfis),
    quem,
    nomeUsuario: (id) => db.usuarios.find((u) => u.id === id)?.nome ?? '',
    nomeCliente: (id) => db.clientes.find((c) => c.id === id)?.nome ?? null,
    crmv: (id) => db.usuarios.find((u) => u.id === id)?.crmv ?? null,
    posseCliente: (id) => void clienteComPermissao(db, quem, id),
    salvar,
  });
  if (clinica) return clinica;

  const retencao = await rotearRetencao(db, metodo, caminho, busca, corpo as Record<string, unknown>, {
    erro: (status, mensagem) => new ErroHttp(status, mensagem),
    json,
    validar,
    exigirLogin: () => exigirLogin(quem),
    exigirPerfil: (...perfis) => exigirPerfil(quem, ...perfis),
    quem,
    nomeUsuario: (id) => db.usuarios.find((u) => u.id === id)?.nome ?? '',
    nomeCliente: (id) => db.clientes.find((c) => c.id === id)?.nome ?? null,
    consultar: async <T,>(url: string) => {
      const [rota, consulta = ''] = url.split('?');
      const r = await rotear(db, 'GET', rota, new URLSearchParams(consulta), {}, cab, null);
      return r.status === 204 ? null : ((await r.json()) as T);
    },
    salvar,
  });
  if (retencao) return retencao;

  // Igual à API: rota que não existe exige login antes de dizer que não existe.
  if (!quem) throw new ErroHttp(401, 'autenticação necessária');
  throw new ErroHttp(404, `No static resource ${caminho.slice(1)}.`);
}

export async function responderMock(endpoint: string, init: RequestInit = {}): Promise<Response> {
  const metodo = (init.method ?? 'GET').toUpperCase();
  const [caminho, consulta = ''] = endpoint.split('?');
  let corpo: Corpo = {};
  let arquivo: File | null = null;
  if (init.body instanceof FormData) {
    const parte = init.body.get('arquivo');
    arquivo = parte instanceof File ? parte : null;
  } else if (typeof init.body === 'string' && init.body) {
    try {
      corpo = JSON.parse(init.body) as Corpo;
    } catch {
      return erro(400, 'corpo da requisição inválido ou mal formatado', caminho);
    }
  }
  try {
    const db = await abrir();
    return await rotear(db, metodo, caminho, new URLSearchParams(consulta), corpo, new Headers(init.headers), arquivo);
  } catch (e) {
    if (e instanceof ErroHttp) {
      const segundos = (e as ErroHttp & { segundos?: number }).segundos;
      return erro(e.status, e.message, caminho, segundos ? { 'Retry-After': String(segundos) } : {});
    }
    throw e;
  }
}
