package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.CategoriaResponseDTO;
import br.com.petvetfarma.api.dto.PrecoResponseDTO;
import br.com.petvetfarma.api.dto.ProdutoRequestDTO;
import br.com.petvetfarma.api.dto.ProdutoResponseDTO;
import br.com.petvetfarma.api.model.ProdutoImagem;
import br.com.petvetfarma.api.service.CatalogoService;
import br.com.petvetfarma.api.service.ImagemProdutoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/** Catálogo: leitura pública (vitrine da loja online), escrita só para dono e funcionário. */
@RestController
@Tag(name = "Catálogo", description = "Produtos, categorias, fotos e preço do granel")
public class ProdutoController {

    private static final String CATALOGO = "hasAnyRole('DONO','FUNCIONARIO')";
    private static final String EQUIPE = "hasAnyRole('DONO','FUNCIONARIO','VETERINARIO')";

    private final CatalogoService catalogoService;
    private final ImagemProdutoService imagemService;

    public ProdutoController(CatalogoService catalogoService, ImagemProdutoService imagemService) {
        this.catalogoService = catalogoService;
        this.imagemService = imagemService;
    }

    @GetMapping("/categorias")
    @Operation(summary = "Categorias de produto (pública)")
    public List<CategoriaResponseDTO> categorias() {
        return catalogoService.listarCategorias();
    }

    @GetMapping("/produtos")
    @Operation(summary = "Busca por nome ou código de barras (pública). A equipe pode pedir os inativos")
    public List<ProdutoResponseDTO> buscar(@RequestParam(defaultValue = "") String busca,
                                           @RequestParam(required = false) Long categoriaId,
                                           @RequestParam(defaultValue = "false") boolean incluirInativos) {
        return catalogoService.buscar(busca, categoriaId, incluirInativos);
    }

    @GetMapping("/produtos/{id}")
    @Operation(summary = "Um produto (público se ativo)")
    public ProdutoResponseDTO buscarPorId(@PathVariable Long id) {
        return catalogoService.buscarPorId(id);
    }

    @GetMapping("/produtos/codigo/{codigo}")
    @PreAuthorize(EQUIPE)
    @Operation(summary = "Produto pelo código de barras (leitor do balcão)")
    public ProdutoResponseDTO buscarPorCodigo(@PathVariable String codigo) {
        return catalogoService.buscarPorCodigoBarras(codigo);
    }

    @GetMapping("/produtos/{id}/preco")
    @Operation(summary = "Preço de uma quantidade: unidades, ou gramas no granel (público)")
    public PrecoResponseDTO preco(@PathVariable Long id, @RequestParam long quantidade) {
        return catalogoService.calcularPreco(id, quantidade);
    }

    @PostMapping("/produtos")
    @PreAuthorize(CATALOGO)
    @Operation(summary = "Cadastra produto")
    public ResponseEntity<ProdutoResponseDTO> cadastrar(@Valid @RequestBody ProdutoRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogoService.cadastrar(dto));
    }

    @PutMapping("/produtos/{id}")
    @PreAuthorize(CATALOGO)
    @Operation(summary = "Edita produto (o tipo de venda não muda)")
    public ProdutoResponseDTO atualizar(@PathVariable Long id, @Valid @RequestBody ProdutoRequestDTO dto) {
        return catalogoService.atualizar(id, dto);
    }

    @PutMapping(path = "/produtos/{id}/imagem", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(CATALOGO)
    @Operation(summary = "Envia ou troca a foto (JPEG, PNG ou WebP, até 1 MB)")
    public ResponseEntity<Void> enviarImagem(@PathVariable Long id, @RequestParam("arquivo") MultipartFile arquivo)
            throws IOException {
        imagemService.salvar(id, arquivo.getBytes());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/produtos/{id}/imagem")
    @Operation(summary = "Foto do produto (pública)")
    public ResponseEntity<byte[]> imagem(@PathVariable Long id, WebRequest requisicao) {
        ProdutoImagem imagem = imagemService.buscar(id);
        // ETag = "impressão digital" da foto. O navegador guarda a foto e, na próxima vez, pergunta
        // "ainda é esta?" (If-None-Match). Se for, a resposta é 304 sem corpo; se a foto mudou, vem a nova.
        String etag = ImagemProdutoService.etag(imagem.getConteudo());
        if (requisicao.checkNotModified(etag)) {
            return null; // o Spring já montou o 304
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(imagem.getTipo()))
                .cacheControl(CacheControl.noCache())
                .eTag(etag)
                .header("X-Content-Type-Options", "nosniff")
                .body(imagem.getConteudo());
    }
}
