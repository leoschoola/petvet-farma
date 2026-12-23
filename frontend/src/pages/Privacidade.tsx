import { Link } from 'react-router-dom';
import { USAR_MOCK } from '../api/config';

export default function Privacidade() {
  return (
    <section className="container pagina" style={{ maxWidth: 720 }}>
      <h1>Privacidade</h1>
      <p className="pagina__sub">O que o sistema guarda sobre você, para quê, e como apagar.</p>
      {USAR_MOCK && (
        <p role="note" className="alerta">
          Este site é uma demonstração: o que você digitar fica só neste navegador. Mesmo assim, não use dados reais.
        </p>
      )}
      <div className="secao">
        <h2>O que guardamos</h2>
        <ul>
          <li><strong>Nome, CPF, telefone e email:</strong> para achar o seu cadastro no balcão e falar sobre pedidos.</li>
          <li><strong>Endereço:</strong> para entregar as compras.</li>
          <li><strong>Pets, vacinas e atendimentos:</strong> para a clínica cuidar deles.</li>
        </ul>
        <p>Número de cartão nunca passa pelo sistema.</p>
      </div>
      <div className="secao">
        <h2>Mensagens no WhatsApp</h2>
        <p>Só enviamos a quem marcou que aceita. Para parar, desmarque em <Link to="/minha-conta">Minha conta</Link> ou avise na loja.</p>
      </div>
      <div className="secao">
        <h2>Apagar meus dados</h2>
        <p>
          Em <Link to="/minha-conta">Minha conta</Link>, use “Excluir minha conta”, ou peça ao dono na loja. Nome, CPF, contato e endereço são apagados
          na hora. As vendas continuam nos números da loja, sem o seu nome.
        </p>
        <p>
          O prontuário dos pets é a exceção: a norma do Conselho Federal de Medicina Veterinária obriga a clínica a guardá-lo por
          pelo menos 5 anos, com o nome do responsável que está no documento. Só a veterinária tem acesso.
        </p>
      </div>
    </section>
  );
}
