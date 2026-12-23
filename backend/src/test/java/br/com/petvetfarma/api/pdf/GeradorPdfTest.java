package br.com.petvetfarma.api.pdf;

import br.com.petvetfarma.api.repository.LojaRepository;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GeradorPdfTest {

    private final DocumentoPdf doc = new DocumentoPdf("Declaração").linha("Peso", null).secao("Vazia", " ")
            .secao("Plano", "Repouso e avaliação. Dose ≤ 5 ml → FC ≥ 180 😀").assinatura("Dra. Paula", "CRMV-SP 1");

    @Test
    void documentoPulaSecaoVaziaEMostraTracoNaLinhaSemValor() {
        assertThat(doc.comoTexto()).contains("Peso: —").contains("Plano\nRepouso").doesNotContain("Vazia");
    }

    @Test
    void pdfTemOMesmoTextoDoDocumentoComAcentos() throws Exception {
        LojaRepository lojas = mock(LojaRepository.class);
        when(lojas.findAll()).thenReturn(List.of());
        PdfReader leitor = new PdfReader(new GeradorPdf(lojas).gerar(doc));
        String texto = new PdfTextExtractor(leitor).getTextFromPage(1);
        assertThat(texto).contains("PetVet Farma").contains("Declaração").contains("avaliação").contains("≤ 5 ml → FC ≥ 180 ?").contains("CRMV-SP 1");
    }
}
