import { useState } from 'react';
import { urlImagem } from '../../api/catalogo';
import type { Produto } from '../../api/tipos';

interface Props {
  produto: Pick<Produto, 'id' | 'nome' | 'temImagem'>;
  versao?: string;
}

/** Foto do produto ou, sem foto, a inicial do nome. */
export default function FotoProduto({ produto, versao }: Props) {
  const [falhou, setFalhou] = useState(false);
  const src = produto.temImagem && !falhou ? urlImagem(produto.id, versao) : '';
  return (
    <div className="foto">
      {src ? <img src={src} alt={produto.nome} loading="lazy" onError={() => setFalhou(true)} /> : <span aria-hidden="true">{produto.nome.charAt(0)}</span>}
    </div>
  );
}
