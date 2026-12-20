package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.repository.ProdutoImagemRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ImagemProdutoServiceTest {

    @Mock private ProdutoImagemRepository imagemRepository;
    @Mock private CatalogoService catalogoService;
    @InjectMocks private ImagemProdutoService service;

    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0};
    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};
    static final byte[] WEBP = {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'};

    @Test
    void reconheceOTipoPelosPrimeirosBytes() {
        assertThat(ImagemProdutoService.detectarTipo(PNG)).isEqualTo("image/png");
        assertThat(ImagemProdutoService.detectarTipo(JPEG)).isEqualTo("image/jpeg");
        assertThat(ImagemProdutoService.detectarTipo(WEBP)).isEqualTo("image/webp");
    }

    @Test
    void recusaHtmlDisfarcadoDeImagem() {
        byte[] html = "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> service.salvar(1L, html))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("a imagem precisa ser JPEG, PNG ou WebP");
        verify(imagemRepository, never()).save(any());
    }

    @Test
    void recusaArquivoMaiorQue1Mb() {
        byte[] grande = new byte[ImagemProdutoService.TAMANHO_MAXIMO + 1];
        System.arraycopy(PNG, 0, grande, 0, PNG.length);

        assertThatThrownBy(() -> service.salvar(1L, grande))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("a imagem pode ter no máximo 1 MB");
    }
}
