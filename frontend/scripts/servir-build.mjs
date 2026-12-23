/**
 * Serve dist/ como a Vercel: aplica os cabeçalhos do vercel.json e devolve o index.html nas rotas do React.
 * O servidor de desenvolvimento não tem CSP; aqui o E2E descobre se ela quebra alguma tela antes de publicar.
 *
 * Uso: npm run build && node scripts/servir-build.mjs [porta]
 */
import { readFile } from 'node:fs/promises';
import { createServer } from 'node:http';
import { extname, join, normalize } from 'node:path';

const raiz = join(import.meta.dirname, '..', 'dist');
const porta = Number(process.argv[2] ?? 4175);
const vercel = JSON.parse(await readFile(join(import.meta.dirname, '..', 'vercel.json'), 'utf8'));
const cabecalhos = Object.fromEntries(vercel.headers[0].headers.map(({ key, value }) => [key, value]));
const TIPOS = {
  '.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css', '.png': 'image/png', '.svg': 'image/svg+xml',
  '.woff': 'font/woff', '.woff2': 'font/woff2',
};

createServer(async (req, res) => {
  const caminho = normalize(decodeURIComponent(new URL(req.url, 'http://localhost').pathname));
  let arquivo = join(raiz, caminho);
  let corpo = extname(caminho) ? await readFile(arquivo).catch(() => null) : null;
  if (!corpo) {
    arquivo = join(raiz, 'index.html');
    corpo = await readFile(arquivo);
  }
  res.writeHead(200, { ...cabecalhos, 'Content-Type': TIPOS[extname(arquivo)] ?? 'application/octet-stream' });
  res.end(corpo);
}).listen(porta, '127.0.0.1', () => console.log(`build em http://localhost:${porta}`));
