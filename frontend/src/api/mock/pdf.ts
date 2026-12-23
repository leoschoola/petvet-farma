/**
 * PDF mínimo escrito à mão, só para a demonstração sem back-end (na API quem gera é o OpenPDF).
 * Um PDF é texto: objetos numerados, uma tabela (xref) com a posição de cada um e um rodapé.
 */
const LARGURA = 90;
const LINHAS_POR_PAGINA = 52;

/** WinAnsi (Windows-1252) cobre o português; travessão e marcador ficam fora do Latin-1, o resto que não couber vira "?". */
/** A fonte da API desenha estes três; a da demonstração não, então viram o equivalente em texto. */
const TROCAS: Record<string, string> = { '≤': '<=', '≥': '>=', '→': '->' };
const ESPECIAIS: Record<string, number> = { '—': 0x97, '–': 0x96, '•': 0x95, '…': 0x85 };
const paraWinAnsi = (t: string) => Array.from(t.replace(/[≤≥→]/g, (c) => TROCAS[c]), (c) => {
  const codigo = c.codePointAt(0) as number;
  return String.fromCharCode(codigo <= 0xff ? codigo : ESPECIAIS[c] ?? 0x3f);
}).join('');
const escapar = (t: string) => paraWinAnsi(t).replace(/[\\()]/g, '\\$&');

function quebrar(texto: string): string[] {
  return texto.split('\n').flatMap((paragrafo) => {
    const linhas: string[] = [];
    let atual = '';
    for (const palavra of paragrafo.split(' ')) {
      if (atual && atual.length + palavra.length + 1 > LARGURA) {
        linhas.push(atual);
        atual = palavra;
      } else {
        atual = atual ? `${atual} ${palavra}` : palavra;
      }
    }
    return [...linhas, atual];
  });
}

export function gerarPdf(titulo: string, texto: string): Uint8Array<ArrayBuffer> {
  const linhas = quebrar(texto);
  const paginas: string[][] = [];
  for (let i = 0; i < Math.max(linhas.length, 1); i += LINHAS_POR_PAGINA) paginas.push(linhas.slice(i, i + LINHAS_POR_PAGINA));

  const objetos: string[] = [
    '<< /Type /Catalog /Pages 2 0 R >>',
    `<< /Type /Pages /Count ${paginas.length} /Kids [${paginas.map((_, i) => `${4 + i * 2} 0 R`).join(' ')}] >>`,
    '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>',
  ];
  paginas.forEach((pagina, i) => {
    const conteudo = [
      'BT', '/F1 15 Tf', '50 790 Td', `(${escapar(i === 0 ? titulo : `${titulo} (continuação)`)}) Tj`, '/F1 10 Tf', '14 TL', 'T*', 'T*',
      ...pagina.map((l) => `(${escapar(l)}) Tj T*`), 'ET',
    ].join('\n');
    objetos.push(`<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 3 0 R >> >> /Contents ${5 + i * 2} 0 R >>`);
    objetos.push(`<< /Length ${conteudo.length} >>\nstream\n${conteudo}\nendstream`);
  });

  let pdf = '%PDF-1.4\n';
  const posicoes = objetos.map((o, i) => {
    const posicao = pdf.length;
    pdf += `${i + 1} 0 obj\n${o}\nendobj\n`;
    return posicao;
  });
  const xref = pdf.length;
  pdf += `xref\n0 ${objetos.length + 1}\n0000000000 65535 f \n${posicoes.map((p) => `${String(p).padStart(10, '0')} 00000 n \n`).join('')}`;
  pdf += `trailer\n<< /Size ${objetos.length + 1} /Root 1 0 R >>\nstartxref\n${xref}\n%%EOF`;
  return Uint8Array.from(pdf, (c) => c.charCodeAt(0));
}
