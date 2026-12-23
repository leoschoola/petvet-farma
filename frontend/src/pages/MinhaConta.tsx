import { useEffect, useState } from 'react';
import { atualizarCliente, buscarCliente } from '../api/clientes';
import { mensagemDeErro } from '../api/config';
import type { Cliente } from '../api/tipos';
import ExcluirCadastro from '../components/Conta/ExcluirCadastro';
import TrocarSenha from '../components/Conta/TrocarSenha';
import FormCliente from '../components/FormCliente';
import { useAuth } from '../context/AuthContext';

/** Cliente: dados, senha e exclusão. Equipe: só a senha (o cadastro dela é do dono). */
export default function MinhaConta() {
  const { usuario, sair } = useAuth();
  const [cliente, setCliente] = useState<Cliente | null>(null);
  const [erro, setErro] = useState('');

  useEffect(() => {
    if (usuario?.clienteId) buscarCliente(usuario.clienteId).then(setCliente).catch((e) => setErro(mensagemDeErro(e)));
  }, [usuario?.clienteId]);

  return (
    <section className="container pagina">
      <h1>Minha conta</h1>
      <p className="pagina__sub">{usuario?.email}</p>
      {erro && <p role="alert" className="alerta">{erro}</p>}
      {cliente && (
        <FormCliente inicial={cliente} textoBotao="Salvar dados"
          onSalvar={async (pedido) => setCliente(await atualizarCliente(cliente.id, pedido))} />
      )}
      <TrocarSenha />
      {cliente && <ExcluirCadastro clienteId={cliente.id} proprio onExcluido={sair} />}
    </section>
  );
}
