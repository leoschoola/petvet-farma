import { Route, Routes } from 'react-router-dom';
import { USAR_MOCK } from './api/config';
import AoTrocarDeTela from './components/AoTrocarDeTela';
import Cabecalho from './components/Cabecalho';
import RotaProtegida from './components/RotaProtegida';
import Rodape from './components/Rodape';
import { AuthProvider } from './context/AuthContext';
import { CarrinhoProvider } from './context/CarrinhoContext';
import AreaEntrega from './pages/AreaEntrega';
import AtendimentoPagina from './pages/AtendimentoPagina';
import Balcao from './pages/Balcao';
import CaixaDia from './pages/CaixaDia';
import Carrinho from './pages/Carrinho';
import Cadastro from './pages/Cadastro';
import Catalogo from './pages/Catalogo';
import ClienteDetalhe from './pages/ClienteDetalhe';
import Clientes from './pages/Clientes';
import Clinica from './pages/Clinica';
import Entrar from './pages/Entrar';
import Equipe from './pages/Equipe';
import Estoque from './pages/Estoque';
import Exames from './pages/Exames';
import Home from './pages/Home';
import MeusPedidos from './pages/MeusPedidos';
import MeusPets from './pages/MeusPets';
import MinhaConta from './pages/MinhaConta';
import NaoEncontrada from './pages/NaoEncontrada';
import Painel from './pages/Painel';
import PedidoDetalhe from './pages/PedidoDetalhe';
import PedidosEquipe from './pages/PedidosEquipe';
import PetClinica from './pages/PetClinica';
import Privacidade from './pages/Privacidade';
import ProdutoEstoque, { NovoProduto } from './pages/ProdutoEstoque';
import Retencao from './pages/Retencao';
import SaudePet from './pages/SaudePet';
import './styles/formulario.css';
import './styles/clinica.css';
import './styles/painel.css';

const EQUIPE = ['DONO', 'FUNCIONARIO', 'VETERINARIO'] as const;

export default function App() {
  return (
    <AuthProvider>
      <CarrinhoProvider>
      <AoTrocarDeTela />
      <Cabecalho />
      {USAR_MOCK && (
        <p className="aviso-demo" role="note">
          Demonstração: dados fictícios, salvos só neste navegador.
        </p>
      )}
      <main>
        <Routes>
          <Route path="/" element={<Home />} />
          <Route path="/entrar" element={<Entrar />} />
          <Route path="/cadastro" element={<Cadastro />} />
          <Route path="/meus-pets" element={<RotaProtegida perfis={['CLIENTE']}><MeusPets /></RotaProtegida>} />
          <Route path="/meus-pets/:id" element={<RotaProtegida perfis={['CLIENTE']}><SaudePet /></RotaProtegida>} />
          <Route path="/clinica" element={<RotaProtegida perfis={['VETERINARIO']}><Clinica /></RotaProtegida>} />
          <Route path="/clinica/pets/:id" element={<RotaProtegida perfis={['VETERINARIO']}><PetClinica /></RotaProtegida>} />
          <Route path="/clinica/atendimentos/:id" element={<RotaProtegida perfis={['VETERINARIO']}><AtendimentoPagina /></RotaProtegida>} />
          <Route path="/painel" element={<RotaProtegida perfis={['DONO']}><Painel /></RotaProtegida>} />
          <Route path="/retencao" element={<RotaProtegida perfis={['DONO']}><Retencao /></RotaProtegida>} />
          <Route path="/area-entrega" element={<RotaProtegida perfis={['DONO']}><AreaEntrega /></RotaProtegida>} />
          <Route path="/exames" element={<RotaProtegida perfis={['DONO']}><Exames /></RotaProtegida>} />
          <Route path="/minha-conta" element={<RotaProtegida><MinhaConta /></RotaProtegida>} />
          <Route path="/clientes" element={<RotaProtegida perfis={[...EQUIPE]}><Clientes /></RotaProtegida>} />
          <Route path="/clientes/:id" element={<RotaProtegida perfis={[...EQUIPE]}><ClienteDetalhe /></RotaProtegida>} />
          <Route path="/produtos" element={<Catalogo />} />
          <Route path="/carrinho" element={<Carrinho />} />
          <Route path="/meus-pedidos" element={<RotaProtegida perfis={['CLIENTE']}><MeusPedidos /></RotaProtegida>} />
          <Route path="/pedidos" element={<RotaProtegida perfis={['DONO', 'FUNCIONARIO']}><PedidosEquipe /></RotaProtegida>} />
          <Route path="/pedidos/:id" element={<RotaProtegida perfis={['CLIENTE', 'DONO', 'FUNCIONARIO']}><PedidoDetalhe /></RotaProtegida>} />
          <Route path="/estoque" element={<RotaProtegida perfis={[...EQUIPE]}><Estoque /></RotaProtegida>} />
          <Route path="/estoque/novo" element={<RotaProtegida perfis={['DONO', 'FUNCIONARIO']}><NovoProduto /></RotaProtegida>} />
          <Route path="/estoque/:id" element={<RotaProtegida perfis={[...EQUIPE]}><ProdutoEstoque /></RotaProtegida>} />
          <Route path="/balcao" element={<RotaProtegida perfis={['DONO', 'FUNCIONARIO']}><Balcao /></RotaProtegida>} />
          <Route path="/caixa" element={<RotaProtegida perfis={['DONO', 'FUNCIONARIO']}><CaixaDia /></RotaProtegida>} />
          <Route path="/equipe" element={<RotaProtegida perfis={['DONO']}><Equipe /></RotaProtegida>} />
          <Route path="/privacidade" element={<Privacidade />} />
          <Route path="*" element={<NaoEncontrada />} />
        </Routes>
      </main>
      <Rodape />
      </CarrinhoProvider>
    </AuthProvider>
  );
}
