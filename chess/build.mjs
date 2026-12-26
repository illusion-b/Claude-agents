// Собирает src/index.html, движок, правила и фигуры в один файл chess.html
import { readFileSync as read, writeFileSync } from 'node:fs';
const nm = 'node_modules/';
const engine = read(nm + 'stockfish/bin/stockfish-19-lite-single.js', 'utf8');
const wasm = read(nm + 'stockfish/bin/stockfish-19-lite-single.wasm').toString('base64');
const rules = `/* chess.js 1.4.0, BSD-2-Clause\n${read(nm + 'chess.js/LICENSE', 'utf8')}*/\nconst Chess=(()=>{const exports={};\n${read(nm + 'chess.js/dist/cjs/chess.js', 'utf8').replace(/\/\/# sourceMappingURL.*/, '')}\nreturn exports.Chess})();`;
const css = read(nm + 'chessground/assets/chessground.cburnett.css', 'utf8');
const names = { pawn: 'p', knight: 'n', bishop: 'b', rook: 'r', queen: 'q', king: 'k' };
let pieces = '', n = 0;
for (const [, type, color, url] of css.matchAll(/piece\.(\w+)\.(white|black)\s*\{\s*background-image:\s*url\(['"]?(data:[^'")]+)/g)) {
  pieces += `.${color[0]}${names[type]}{background-image:url("${url}")}\n`; n++;
}
if (n !== 12) throw new Error('ожидалось 12 фигур, найдено ' + n);
const parts = { ENGINE: engine, WASM: wasm, RULES: rules, PIECES: pieces };
for (const [k, v] of Object.entries(parts)) if (/<\/script|<!--/i.test(v)) throw new Error('опасный текст в ' + k);
const out = read('src/index.html', 'utf8').replace(/\/\*@(\w+)@\*\//g, (_, k) => parts[k]);
writeFileSync('chess.html', out);
console.log('chess.html', (out.length / 1e6).toFixed(1), 'МБ');
