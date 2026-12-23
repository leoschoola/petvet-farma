package br.com.petvetfarma.api.pdf;

import br.com.petvetfarma.api.model.Loja;
import br.com.petvetfarma.api.repository.LojaRepository;
import org.openpdf.text.Chunk;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;

/** Desenha um {@link DocumentoPdf} em A4 com o cabeçalho da loja. Só aqui o código conhece a biblioteca de PDF. */
@Component
public class GeradorPdf {

    private static final Color VERMELHO = new Color(0xC4, 0x16, 0x1C);
    private static final Font MARCA = new Font(Font.HELVETICA, 14, Font.BOLD, VERMELHO);
    private static final Font PEQUENA = new Font(Font.HELVETICA, 8, Font.NORMAL, Color.DARK_GRAY);
    private static final Font TITULO = new Font(Font.HELVETICA, 16, Font.BOLD);
    private static final Font ROTULO = new Font(Font.HELVETICA, 10, Font.BOLD);
    private static final Font TEXTO = new Font(Font.HELVETICA, 10, Font.NORMAL);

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
        Paragraph titulo = new Paragraph(doc.titulo(), TITULO);
        titulo.setSpacingBefore(14);
        titulo.setSpacingAfter(10);
        pdf.add(titulo);
        for (DocumentoPdf.Bloco bloco : doc.blocos()) {
            switch (bloco) {
                case DocumentoPdf.Linha l -> {
                    Paragraph p = new Paragraph();
                    p.add(new Chunk(l.rotulo() + ": ", ROTULO));
                    p.add(new Chunk(l.valor(), TEXTO));
                    pdf.add(p);
                }
                case DocumentoPdf.Secao s -> {
                    Paragraph t = new Paragraph(s.titulo(), ROTULO);
                    t.setSpacingBefore(10);
                    pdf.add(t);
                    pdf.add(new Paragraph(s.texto(), TEXTO));
                }
                case DocumentoPdf.Assinatura a -> {
                    Paragraph linha = new Paragraph("\n\n______________________________________", TEXTO);
                    linha.setAlignment(Element.ALIGN_CENTER);
                    pdf.add(linha);
                    Paragraph nome = new Paragraph(a.nome() + "\n" + a.detalhe(), PEQUENA);
                    nome.setAlignment(Element.ALIGN_CENTER);
                    pdf.add(nome);
                }
            }
        }
        pdf.close();
        return saida.toByteArray();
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
