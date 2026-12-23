package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.NotificacaoDTO;
import br.com.petvetfarma.api.repository.NotificacaoRepository;
import br.com.petvetfarma.api.security.UsuarioLogadoService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Avisos de quem está logado. Ninguém lê os avisos de outra pessoa: o id vem do token, não da URL. */
@Service
public class NotificacaoService {

    private final NotificacaoRepository repository;
    private final UsuarioLogadoService usuarioLogadoService;

    public NotificacaoService(NotificacaoRepository repository, UsuarioLogadoService usuarioLogadoService) {
        this.repository = repository;
        this.usuarioLogadoService = usuarioLogadoService;
    }

    @Transactional(readOnly = true)
    public NotificacaoDTO minhas() {
        Long id = usuarioLogadoService.atual().id();
        return new NotificacaoDTO(repository.countByUsuarioIdAndLidaFalse(id),
                repository.findByUsuarioIdOrderByCriadoEmDescIdDesc(id, PageRequest.of(0, 30)).stream()
                        .map(n -> new NotificacaoDTO.Aviso(n.getId(), n.getTexto(),
                                n.getPedido() == null ? null : n.getPedido().getId(), n.isLida(), n.getCriadoEm()))
                        .toList());
    }

    @Transactional
    public void marcarTodasComoLidas() {
        repository.marcarTodasComoLidas(usuarioLogadoService.atual().id());
    }
}
