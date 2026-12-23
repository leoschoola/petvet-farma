import { Link } from 'react-router-dom';
import './Rodape.css';

export default function Rodape() {
  return (
    <footer className="rodape">
      <div className="container">
        <p>PetVet Farma · Ração, farmácia e clínica para cães e gatos</p>
        <p>Projeto de portfólio. Preços e cadastros de demonstração são fictícios.</p>
        <p>
          <Link to="/privacidade">Privacidade</Link>
          <a href="https://github.com/leoschoola/petvet-farma">Código no GitHub</a>
        </p>
      </div>
    </footer>
  );
}
