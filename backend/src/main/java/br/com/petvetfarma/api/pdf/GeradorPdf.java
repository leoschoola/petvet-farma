package br.com.petvetfarma.api.pdf;

import br.com.petvetfarma.api.model.Loja;
import br.com.petvetfarma.api.repository.LojaRepository;
import org.openpdf.text.Chunk;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

/** Desenha um {@link DocumentoPdf} em A4 com o cabeçalho da loja. Só aqui o código conhece a biblioteca de PDF. */
@Component
public class GeradorPdf {

    private static final Color VERMELHO = new Color(0xC4, 0x16, 0x1C);
    // A Helvetica embutida no PDF só tem o alfabeto Windows-1252 e SOME com os outros caracteres: "dose ≤ 5 ml"
    // sairia "dose  5 ml". Por isso o documento leva a própria fonte (Liberation Sans, licença SIL OFL).
    private static final BaseFont NORMAL = carregar("LiberationSans-Regular.ttf");
    private static final BaseFont NEGRITO = carregar("LiberationSans-Bold.ttf");
    private static final Font MARCA = new Font(NEGRITO, 14, Font.NORMAL, VERMELHO);
    private static final Font PEQUENA = new Font(NORMAL, 8, Font.NORMAL, Color.DARK_GRAY);
    private static final Font TITULO = new Font(NEGRITO, 16);
    private static final Font ROTULO = new Font(NEGRITO, 10);
    private static final Font TEXTO = new Font(NORMAL, 10);

    private final LojaRepository lojaRepository;

    public GeradorPdf(LojaRepository lojaRepository) {
        this.lojaRepository = lojaRepository;
    }

    public byte[] gerar(DocumentoPdf doc) {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        Document pdf = new Document(PageSize.A4, 50, 50, 45, 45);
        PdfWriter.getInstance(pdf, saida);
        pdf.addTitle(doc.titulo());
        pdf.open();
        cabecalho(pdf);
        Paragraph titulo = new Paragraph(desenhavel(doc.titulo()), TITULO);
        titulo.setSpacingBefore(14);
        titulo.setSpacingAfter(10);
        pdf.add(titulo);
        for (DocumentoPdf.Bloco bloco : doc.blocos()) {
            switch (bloco) {
                case DocumentoPdf.Linha l -> {
                    Paragraph p = new Paragraph();
                    p.add(new Chunk(l.rotulo() + ": ", ROTULO));
                    p.add(new Chunk(desenhavel(l.valor()), TEXTO));
                    pdf.add(p);
                }
                case DocumentoPdf.Secao s -> {
                    Paragraph t = new Paragraph(desenhavel(s.titulo()), ROTULO);
                    t.setSpacingBefore(10);
                    pdf.add(t);
                    pdf.add(new Paragraph(desenhavel(s.texto()), TEXTO));
                }
                case DocumentoPdf.Assinatura a -> {
                    Paragraph linha = new Paragraph("\n\n______________________________________", TEXTO);
                    linha.setAlignment(Element.ALIGN_CENTER);
                    pdf.add(linha);
                    Paragraph nome = new Paragraph(desenhavel(a.nome() + "\n" + a.detalhe()), PEQUENA);
                    nome.setAlignment(Element.ALIGN_CENTER);
                    pdf.add(nome);
                }
            }
        }
        pdf.close();
        return saida.toByteArray();
    }

    private static BaseFont carregar(String arquivo) {
        try (InputStream fonte = GeradorPdf.class.getResourceAsStream("/fontes/" + arquivo)) {
            return BaseFont.createFont(arquivo, BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true, fonte.readAllBytes(), null);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** O que nem esta fonte desenha (um emoji, por exemplo) vira "?": visível, em vez de sumir calado. */
    static String desenhavel(String texto) {
        StringBuilder sb = new StringBuilder();
        texto.codePoints().forEach(c -> sb.appendCodePoint(c == '\n' || c == '\t' || NORMAL.charExists(c) ? c : '?'));
        return sb.toString();
    }

    private void cabecalho(Document pdf) {
        Loja loja = lojaRepository.findAll().stream().findFirst().orElse(null);
        pdf.add(new Paragraph(loja == null ? "PetVet Farma" : loja.getNome(), MARCA));
        if (loja != null) {
            pdf.add(new Paragraph(loja.getLogradouro() + ", " + loja.getNumero() + " - " + loja.getBairro() + ", "
                    + loja.getCidade() + " - " + loja.getUf() + " · Tel. " + loja.getTelefone(), PEQUENA));
        }
    }
}
