package br.com.petvetfarma.api.mapper;

import br.com.petvetfarma.api.dto.CategoriaResponseDTO;
import br.com.petvetfarma.api.dto.LoteResponseDTO;
import br.com.petvetfarma.api.dto.MovimentacaoResponseDTO;
import br.com.petvetfarma.api.dto.ProdutoResponseDTO;
import br.com.petvetfarma.api.model.Categoria;
import br.com.petvetfarma.api.model.Lote;
import br.com.petvetfarma.api.model.MovimentacaoEstoque;
import br.com.petvetfarma.api.model.Produto;
import org.springframework.stereotype.Component;

@Component
public class ProdutoMapper {

    public CategoriaResponseDTO paraResponse(Categoria categoria) {
        return new CategoriaResponseDTO(categoria.getId(), categoria.getNome());
    }

    /** @param paraEquipe o estoque mínimo é dado interno: o público recebe null */
    public ProdutoResponseDTO paraResponse(Produto p, boolean temImagem, boolean disponivel, boolean paraEquipe) {
        return new ProdutoResponseDTO(p.getId(), p.getNome(), p.getDescricao(), paraResponse(p.getCategoria()),
                p.getCodigoBarras(), p.getEspecie(), p.getTipoVenda(), p.getPreco(), p.isExigeReceita(),
                p.isControlaValidade(), p.isControlado(), paraEquipe ? p.getEstoqueMinimo() : null, p.isAtivo(), temImagem, disponivel);
    }

    public LoteResponseDTO paraResponse(Lote lote) {
        return new LoteResponseDTO(lote.getId(), lote.getCodigo(), lote.getValidade(), lote.getQuantidadeAtual());
    }

    /** @param mostrarCusto só o dono vê o custo de compra */
    public MovimentacaoResponseDTO paraResponse(MovimentacaoEstoque m, boolean mostrarCusto) {
        return new MovimentacaoResponseDTO(m.getId(), m.getTipo(), m.getQuantidade(), m.getLote().getCodigo(),
                mostrarCusto ? m.getCustoUnitario() : null, m.getMotivo(), m.getUsuario().getNome(), m.getCriadoEm());
    }
}
