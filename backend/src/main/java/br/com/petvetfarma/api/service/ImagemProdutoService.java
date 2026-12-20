package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.exception.RecursoNaoEncontradoException;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.model.ProdutoImagem;
import br.com.petvetfarma.api.repository.ProdutoImagemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Foto do produto. O tipo do arquivo é descoberto pelos primeiros bytes ("assinatura" ou
 * "magic number"), nunca pelo nome ou pelo Content-Type que o navegador manda: esses dois o
 * cliente escolhe à vontade. Assim ninguém sobe um HTML chamado "foto.png".
 */
@Service
public class ImagemProdutoService {

    public static final int TAMANHO_MAXIMO = 1024 * 1024;

    private final ProdutoImagemRepository imagemRepository;
    private final CatalogoService catalogoService;

    public ImagemProdutoService(ProdutoImagemRepository imagemRepository, CatalogoService catalogoService) {
        this.imagemRepository = imagemRepository;
        this.catalogoService = catalogoService;
    }

    @Transactional
    public void salvar(Long produtoId, byte[] conteudo) {
        catalogoService.buscarEntidade(produtoId);
        if (conteudo == null || conteudo.length == 0) {
            throw new RegraNegocioException("envie uma imagem");
        }
        if (conteudo.length > TAMANHO_MAXIMO) {
            throw new RegraNegocioException("a imagem pode ter no máximo 1 MB");
        }
        String tipo = detectarTipo(conteudo);
        if (tipo == null) {
            throw new RegraNegocioException("a imagem precisa ser JPEG, PNG ou WebP");
        }
        imagemRepository.findById(produtoId).ifPresentOrElse(
                imagem -> imagem.trocar(tipo, conteudo),
                () -> imagemRepository.save(new ProdutoImagem(produtoId, tipo, conteudo)));
    }

    @Transactional(readOnly = true)
    public ProdutoImagem buscar(Long produtoId) {
        catalogoService.buscarVisivel(produtoId);
        return imagemRepository.findById(produtoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("produto sem imagem"));
    }

    /** Hash SHA-256 do conteúdo, em hexadecimal: muda sempre que a foto muda. */
    public static String etag(byte[] conteudo) {
        try {
            return '"' + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(conteudo), 0, 16) + '"';
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }

    static String detectarTipo(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
                && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) {
            return "image/png";
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        return null;
    }
}
