package br.com.petvetfarma.api.pdf;

import java.util.ArrayList;
import java.util.List;

/**
 * O conteúdo de um documento, sem saber nada de PDF: título, linhas "rótulo: valor", seções de texto
 * e linhas de assinatura. Os services montam isto; o {@link GeradorPdf} transforma em bytes.
 * Separar "o que dizer" de "como desenhar" deixa o service testável sem abrir PDF.
 */
public final class DocumentoPdf {

    public sealed interface Bloco permits Linha, Secao, Assinatura {}
    public record Linha(String rotulo, String valor) implements Bloco {}
    public record Secao(String titulo, String texto) implements Bloco {}
    public record Assinatura(String nome, String detalhe) implements Bloco {}

    private final String titulo;
    private final List<Bloco> blocos = new ArrayList<>();

    public DocumentoPdf(String titulo) {
        this.titulo = titulo;
    }

    public DocumentoPdf linha(String rotulo, String valor) {
        blocos.add(new Linha(rotulo, valor == null || valor.isBlank() ? "—" : valor));
        return this;
    }

    /** Seção vazia não entra (rascunho sem objetivo, por exemplo). */
    public DocumentoPdf secao(String titulo, String texto) {
        if (texto != null && !texto.isBlank()) {
            blocos.add(new Secao(titulo, texto));
        }
        return this;
    }

    public DocumentoPdf assinatura(String nome, String detalhe) {
        blocos.add(new Assinatura(nome, detalhe));
        return this;
    }

    public String titulo() { return titulo; }
    public List<Bloco> blocos() { return List.copyOf(blocos); }

    /** Texto puro, na mesma ordem do PDF: útil em teste e para conferir o que sai. */
    public String comoTexto() {
        StringBuilder sb = new StringBuilder(titulo).append('\n');
        for (Bloco b : blocos) {
            switch (b) {
                case Linha l -> sb.append(l.rotulo()).append(": ").append(l.valor()).append('\n');
                case Secao s -> sb.append(s.titulo()).append('\n').append(s.texto()).append('\n');
                case Assinatura a -> sb.append("________ ").append(a.nome()).append(" (").append(a.detalhe()).append(")\n");
            }
        }
        return sb.toString();
    }
}
