package br.com.petvetfarma.api.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** Resposta de PDF: tipo certo, nome do arquivo e sem cache (documento com dado pessoal não fica em proxy). */
final class Pdfs {

    private Pdfs() {
    }

    static ResponseEntity<byte[]> resposta(byte[] pdf, String nomeArquivo) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .cacheControl(CacheControl.noStore())
                .header("Content-Disposition", ContentDisposition.inline().filename(nomeArquivo).build().toString())
                .body(pdf);
    }
}
