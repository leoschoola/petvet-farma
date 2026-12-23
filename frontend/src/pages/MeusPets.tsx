import ListaPets from '../components/Pets/ListaPets';
import { useAuth } from '../context/AuthContext';

export default function MeusPets() {
  const { usuario } = useAuth();
  return (
    <section className="container pagina">
      <h1>Meus pets</h1>
      <p className="pagina__sub">Olá, {usuario?.nome.split(' ')[0]}. Atendemos cães e gatos.</p>
      {usuario?.clienteId ? (
        <ListaPets clienteId={usuario.clienteId} comSaude />
      ) : (
        <p className="alerta">Sua conta ainda não está ligada a um cadastro de cliente. Fale com a loja.</p>
      )}
    </section>
  );
}
