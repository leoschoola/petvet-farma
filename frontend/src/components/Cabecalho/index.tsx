import { Link } from 'react-router-dom';
import './Cabecalho.css';

/** Logo sempre visível e clicável: volta ao início (pedido do Leo no feedback da v1). */
export default function Cabecalho() {
  return (
    <header className="cabecalho">
      <div className="container cabecalho__conteudo">
        <Link to="/" className="cabecalho__marca" aria-label="PetVet Farma, voltar ao início">
          <img src="/logo.png" alt="" width={34} height={34} />
          <span>PetVet Farma</span>
        </Link>
      </div>
    </header>
  );
}
