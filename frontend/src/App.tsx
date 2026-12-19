import { Route, Routes } from 'react-router-dom';
import Cabecalho from './components/Cabecalho';
import Rodape from './components/Rodape';
import Home from './pages/Home';
import NaoEncontrada from './pages/NaoEncontrada';
import { USAR_MOCK } from './api/config';

export default function App() {
  return (
    <>
      <Cabecalho />
      {USAR_MOCK && (
        <p className="aviso-demo" role="note">
          Demonstração: dados fictícios, nada é salvo de verdade.
        </p>
      )}
      <main>
        <Routes>
          <Route path="/" element={<Home />} />
          <Route path="*" element={<NaoEncontrada />} />
        </Routes>
      </main>
      <Rodape />
    </>
  );
}
