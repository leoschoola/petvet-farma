import { Component, type ReactNode } from 'react';

/** Sem isto, um erro ao desenhar uma tela deixa o site inteiro em branco. */
export default class LimiteDeErro extends Component<{ children: ReactNode }, { quebrou: boolean }> {
  state = { quebrou: false };

  static getDerivedStateFromError() {
    return { quebrou: true };
  }

  render() {
    if (!this.state.quebrou) return this.props.children;
    return (
      <main className="container pagina" role="alert">
        <h1>Algo deu errado</h1>
        <p className="pagina__sub">A tela não abriu. Os seus dados não foram perdidos.</p>
        <a className="botao" href="/">Voltar ao início</a>
      </main>
    );
  }
}
