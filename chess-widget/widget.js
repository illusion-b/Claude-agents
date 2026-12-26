// Шахматы. Ход бота даёт Stockfish на stockfish.online, без сети думает свой движок ниже.
const M = Modifier, P = ColorProvider, middle = Alignment.CenterVertically;
const K = { ground: P("#64162C", "#2C0713"), ink: P("#FFFFFF", "#FFFFFF"), soft: P("#EBCFD2", "#D8BCC0"), box: P("#4A0F21", "#4A1525"), line: P("#B87684", "#8F5560"), accent: P("#FFD166", "#FFD166"), onAccent: P("#2C0713", "#2C0713") };
const LIGHT = "#F6DCC4", DARK = "#B9544A", LAST = "#FFD98A", LASTD = "#E09A45", INK = "#2C0713";
const DEPTH = 15, THINK = 400;   // глубина Stockfish (15 = предел сайта), мс на ход без сети
const START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

// ПРАВИЛА. Доска 0x88: a8 = 0, h1 = 119. Фигуры 1..6 = пешка, конь, слон, ладья, ферзь, король; +8 = чёрные.
const LET = " pnbrqk", NAME = ["", "Пешка", "Конь", "Слон", "Ладья", "Ферзь", "Король"];
const sq = i => "abcdefgh"[i & 7] + (8 - (i >> 4)), un = q => "abcdefgh".indexOf(q[0]) + (8 - q[1]) * 16;
const LEAP = [-33, -31, -18, -14, 14, 18, 31, 33], DIAG = [-17, -15, 15, 17], ORTH = [-16, -1, 1, 16], ALL = [...DIAG, ...ORTH];
const DIRS = [null, null, LEAP, DIAG, ORTH, ALL, ALL];
const parse = fen => {
  const [rows, t, c, e, h, n] = fen.split(" "), p = { b: new Int8Array(128), t: t === "w" ? 0 : 8, c: 0, e: e === "-" ? -1 : un(e), h: +h, n: +n, k: [0, 0] };
  rows.split("/").forEach((r, y) => { let x = 0; for (const ch of r) { if (ch > "0" && ch < "9") { x += +ch; continue; } const v = LET.indexOf(ch.toLowerCase()) + (ch >= "a" ? 8 : 0); if ((v & 7) === 6) p.k[v >> 3] = y * 16 + x; p.b[y * 16 + x++] = v; } });
  [..."KQkq"].forEach((x, i) => { if (c.includes(x)) p.c |= 1 << i; });
  return p;
};
const toFen = p => {
  let s = "";
  for (let y = 0; y < 8; y++) { let gap = 0; for (let x = 0; x < 8; x++) { const v = p.b[y * 16 + x]; if (!v) { gap++; continue; } if (gap) s += gap; gap = 0; s += v > 8 ? LET[v & 7] : LET[v].toUpperCase(); } if (gap) s += gap; if (y < 7) s += "/"; }
  return [s, p.t ? "b" : "w", [..."KQkq"].filter((x, i) => p.c >> i & 1).join("") || "-", p.e < 0 ? "-" : sq(p.e), p.h, p.n].join(" ");
};
const hit = (p, s, by) => {   // бьёт ли сторона by поле s
  const b = p.b, d = by ? -16 : 16;
  for (const x of [d - 1, d + 1]) if (!((s + x) & 136) && b[s + x] === 1 + by) return true;
  for (const x of LEAP) if (!((s + x) & 136) && b[s + x] === 2 + by) return true;
  for (let i = 0; i < 8; i++) { const x = ALL[i]; for (let to = s + x, one = true; !(to & 136); to += x, one = false) { const v = b[to]; if (!v) continue; if ((v & 8) === by) { const k = v & 7; if (k === 5 || k === (i < 4 ? 3 : 4) || (one && k === 6)) return true; } break; } }
  return false;
};
// Ход = from | to << 7 | превращение << 14
const gen = (p, caps) => {
  const b = p.b, out = [], t = p.t, up = t ? 16 : -16;
  for (let s = 0; s < 120; s++) {
    if (s & 136) { s += 7; continue; }
    const v = b[s];
    if (!v || (v & 8) !== t) continue;
    const k = v & 7;
    if (k === 1) {
      const add = to => { const y = to >> 4; if (y === 0 || y === 7) { out.push(s | to << 7 | 5 << 14); if (!caps) out.push(s | to << 7 | 4 << 14, s | to << 7 | 3 << 14, s | to << 7 | 2 << 14); } else out.push(s | to << 7); };
      const one = s + up;
      if (!b[one] && (!caps || (one >> 4) % 7 === 0)) { add(one); if (!caps && (s >> 4) === (t ? 1 : 6) && !b[one + up]) out.push(s | (one + up) << 7); }
      for (const to of [one - 1, one + 1]) if (!(to & 136) && ((b[to] && (b[to] & 8) !== t) || to === p.e)) add(to);
      continue;
    }
    for (const d of DIRS[k]) for (let to = s + d; !(to & 136); to += d) { const w = b[to]; if (w ? (w & 8) !== t : !caps) out.push(s | to << 7); if (w || k === 2 || k === 6) break; }
    if (k === 6 && !caps && !hit(p, s, t ^ 8)) {
      const c = t ? p.c >> 2 : p.c;
      if (c & 1 && !b[s + 1] && !b[s + 2] && !hit(p, s + 1, t ^ 8)) out.push(s | (s + 2) << 7);
      if (c & 2 && !b[s - 1] && !b[s - 2] && !b[s - 3] && !hit(p, s - 1, t ^ 8)) out.push(s | (s - 2) << 7);
    }
  }
  return out;
};
const RIGHTS = { 0: 8, 4: 12, 7: 4, 112: 2, 116: 3, 119: 1 };
const make = (p, m) => {   // возвращает, как взять ход назад; null = король под боем
  const b = p.b, s = m & 127, to = m >> 7 & 127, v = b[s], t = p.t, k = v & 7, old = [p.c, p.e, p.h, b[to]], ep = k === 1 && to === p.e, castle = k === 6 && Math.abs(to - s) === 2;
  b[s] = 0; b[to] = m >> 14 ? (m >> 14) + t : v;
  if (ep) b[to + (t ? -16 : 16)] = 0;
  if (k === 6) p.k[t >> 3] = to;
  if (castle) { const r = to > s ? to + 1 : to - 2; b[(s + to) / 2] = b[r]; b[r] = 0; }
  p.c &= ~((RIGHTS[s] ?? 0) | (RIGHTS[to] ?? 0));
  p.e = k === 1 && Math.abs(to - s) === 32 ? (s + to) / 2 : -1;
  p.h = k === 1 || old[3] ? 0 : p.h + 1; if (t) p.n++;
  p.t = t ^ 8;
  const back = () => { p.t = t; if (t) p.n--; [p.c, p.e, p.h] = old; b[s] = v; b[to] = old[3]; if (ep) b[to + (t ? -16 : 16)] = 1 + (t ^ 8); if (k === 6) p.k[t >> 3] = s; if (castle) { const r = to > s ? to + 1 : to - 2; b[r] = b[(s + to) / 2]; b[(s + to) / 2] = 0; } };
  if (hit(p, p.k[t >> 3], t ^ 8)) { back(); return null; }
  return back;
};
const legal = p => gen(p).filter(m => { const back = make(p, m); back?.(); return back; });
const inCheck = p => hit(p, p.k[p.t >> 3], p.t ^ 8);
const code = m => sq(m & 127) + sq(m >> 7 & 127) + (m >> 14 ? LET[m >> 14] : "");

// ЗАПАСНОЙ ДВИЖОК: альфа-бета с углублением, пока есть время
const VAL = [0, 100, 320, 330, 500, 950, 0];
const place = (k, y, x, ending) => {   // y: 0 = своя последняя горизонталь
  const c = 3.5 - Math.max(Math.abs(x - 3.5), Math.abs(y - 3.5));
  return k === 1 ? [0, 80, 35, 18, 10, 4, 0, 0][y] + (x > 1 && x < 6 && y > 2 && y < 5 ? 14 : 0) : k === 2 ? c * 14 - 25 : k === 3 ? c * 7 - 8 - (y === 7 ? 6 : 0) : k === 4 ? (y === 1 ? 18 : x === 3 || x === 4 ? 5 : 0) : k === 5 ? c * 3 : ending ? c * 14 : (y === 7 ? (x === 6 || x === 2 ? 32 : x === 4 ? 0 : 8) : -25 * (7 - y));
};
const PST = [0, 1].map(end => Array.from({ length: 16 }, (_, v) => Array.from({ length: 128 }, (_, s) => (v & 7 && (v & 7) < 7 && !(s & 136) ? VAL[v & 7] + place(v & 7, v > 8 ? 7 - (s >> 4) : s >> 4, s & 7, end) : 0))));
const score = p => { let sum = 0, big = 0; const b = p.b; for (let s = 0; s < 120; s++) { if (s & 136) { s += 7; continue; } if ((b[s] & 7) > 1 && (b[s] & 7) < 6) big += VAL[b[s] & 7]; } const T = PST[big < 2600 ? 1 : 0]; for (let s = 0; s < 120; s++) { if (s & 136) { s += 7; continue; } const v = b[s]; if (v) sum += v > 8 ? -T[v][s] : T[v][s]; } return p.t ? -sum : sum; };
const think = (p, ms, seen = []) => {
  const end = Date.now() + ms, hist = new Int32Array(1 << 14); let nodes = 0;
  const order = (list, first) => { const w = m => (m === first ? 1e9 : p.b[m >> 7 & 127] ? 1e7 + VAL[p.b[m >> 7 & 127] & 7] * 10 - VAL[p.b[m & 127] & 7] : m >> 14 ? 1e6 : hist[m & 16383]); return list.map(m => [w(m), m]).sort((x, y) => y[0] - x[0]).map(x => x[1]); };
  const tick = () => { if ((++nodes & 511) === 0 && (nodes > 30000 || Date.now() > end)) throw "time"; };
  const calm = (a, z) => { tick(); const s = score(p); if (s >= z) return s; a = Math.max(a, s); for (const m of order(gen(p, true))) { const back = make(p, m); if (!back) continue; let v; try { v = -calm(-z, -a); } finally { back(); } if (v >= z) return v; a = Math.max(a, v); } return a; };
  const dive = (d, a, z, ply, pass) => {
    const chk = inCheck(p); if (chk) d++;
    if (d <= 0) return calm(a, z);
    tick(); if (p.h >= 100) return 0;
    if (!chk && !pass && d > 2 && score(p) >= z) { const e = p.e; p.t ^= 8; p.e = -1; let v; try { v = -dive(d - 3, -z, 1 - z, ply + 1, true); } finally { p.t ^= 8; p.e = e; } if (v >= z && v < 9e4) return z; }
    let any = false;
    for (const m of order(gen(p))) { const quiet = !p.b[m >> 7 & 127], back = make(p, m); if (!back) continue; let v; try { v = any ? -dive(d - 1, -a - 1, -a, ply + 1) : -z; if (!any || (v > a && v < z)) v = -dive(d - 1, -z, -a, ply + 1); } finally { back(); } any = true; if (v >= z) { if (quiet) hist[m & 16383] += d * d; return v; } a = Math.max(a, v); }
    return any ? a : chk ? ply - 1e5 : 0;
  };
  let list = order(legal(p)), best = list[0];
  try { for (let d = 1; d < 30; d++) { let a = -1e6, top = list[0]; for (const m of list) { const back = make(p, m); let v; try { v = seen.includes(posKey(toFen(p))) ? 0 : -dive(d - 1, -1e6, -a, 1); } finally { back(); } if (v > a) { a = v; top = m; best = d === 1 || m === list[0] || v > -1e5 ? m : best; } } best = top; list = order(list, top); if (Math.abs(a) > 9e4) break; } } catch (e) { if (e !== "time") throw e; }
  return best;
};

// ПАРТИЯ. s.log = позиции до каждого хода и сам ход: { f, m }
const posKey = fen => fen.split(" ").slice(0, 4).join(" ");
const read = s => {
  const p = parse(s.fen), moves = legal(p), chk = inCheck(p), same = s.log.filter(x => posKey(x.f) === posKey(s.fen)).length, men = [...p.b].filter(v => v && (v & 7) !== 6).map(v => v & 7), mine = (p.t ? "b" : "w") === s.me;
  const end = !moves.length ? (chk ? (mine ? "Мат, бот выиграл" : "Мат, вы выиграли!") : "Ничья, пат") : same > 1 ? "Ничья, повтор" : p.h >= 100 ? "Ничья, 50 ходов" : !men.length || (men.length === 1 && (men[0] === 2 || men[0] === 3)) ? "Ничья, мало фигур" : null;
  return { p, moves: moves.filter(m => !(m >> 14) || m >> 14 === 5), all: moves, end, chk, mine, says: end ?? (!mine ? "Ход бота" : chk ? "Вам шах" : "Ваш ход") };
};
const push = (s, m) => { const p = parse(s.fen); make(p, m); s.log = [...s.log, { f: s.fen, m: code(m) }].slice(-300); s.fen = toFen(p); s.sel = null; };
const ask = async (s, all) => {   // ход Stockfish из сети
  const r = await fetch("https://stockfish.online/api/s/v2.php?fen=" + encodeURIComponent(s.fen) + "&depth=" + DEPTH);   // сам обрывается через 15 с
  if (!r.ok) throw new Error("status " + r.status);
  const word = String((await r.json())?.bestmove ?? "").replace("bestmove ", "").split(" ")[0], m = all.find(x => code(x) === word);
  if (m === undefined) throw new Error("no move");
  return m;
};
const reply = async s => {
  const g = read(s);
  if (g.end || g.mine) return;
  let m;
  try { m = await ask(s, g.all); s.off = false; } catch { m = think(g.p, THINK, s.log.map(x => posKey(x.f))); s.off = true; }
  push(s, m);
};
const fresh = (s, me) => { s.prev = s.log.length ? { fen: s.fen, me: s.me, log: s.log } : s.prev; s.fen = START; s.log = []; s.me = me; s.sel = null; s.list = {}; };

// ФИГУРЫ: плоские силуэты в клетке 45 x 45
const SHAPE = ["",
  "M22.5 10a5.5 5.5 0 0 1 3.6 9.7c3 1.8 3.9 5 3.4 8.3c3 1.6 5 4.5 5 9H10.5c0-4.5 2-7.4 5-9c-.5-3.3.4-6.5 3.4-8.3a5.5 5.5 0 0 1 3.6-9.7z",
  "M24 8c8 2 12 10 12 20v9H14c0-7 3-9 7-13c-3 1-6 1-8 4l-4-1l-1-4l7-10l1-5l4 2z",
  "M22.5 5a2.5 2.5 0 0 1 2 4c5 3.5 7.5 8 7.5 12c0 3-1.5 5-3 6.5l1.5 5.5h4v4H10.5v-4h4l1.5-5.5c-1.5-1.5-3-3.5-3-6.5c0-4 2.5-8.5 7.5-12a2.5 2.5 0 0 1 2-4z",
  "M10 9h5v4h5v-4h5v4h5v-4h5v9l-4 3v10l4 4v3H10v-3l4-4V21l-4-3z",
  "M7 12l8 10l2-14l5.5 12l5.5-12l2 14l8-10l-4 19l1 6H10l1-6z",
  "M21 4h3v3.5h3.5v3H24v4.5c8-5 14 0 13 6c-.5 4-4 6-5 9l1 7H12l1-7c-1-3-4.5-5-5-9c-1-6 5-11 13-6v-4.5h-3.5v-3H21z"].map(x => x && Path(x));
const man = (d, v, w = 1.5) => { d.drawPath({ path: SHAPE[v & 7], color: v > 8 ? INK : "#FFFFFF" }); d.drawPath({ path: SHAPE[v & 7], color: v > 8 ? "#F6DCC4" : INK, style: Stroke({ width: v > 8 ? w / 2 : w }) }); };
const DARKS = Array.from({ length: 64 }, (_, i) => i).filter(i => (i + (i >> 3)) & 1);

const say = (text, size, weight, color, m = M, more) => Text(String(text), m, { fontSize: size, fontWeight: weight, color, letterSpacing: 0, maxLines: 1, overflow: TextOverflow.Ellipsis, ...more });
const key = (icon, says, name, on = true, strong, size = 40) => FilledIconButton(M.size(size), { onClick: action(name), enabled: on, colors: IconButtonDefaults.filledIconButtonColors({ containerColor: strong ? K.accent : K.box, contentColor: strong ? K.onAccent : K.ink }) }, Icon(icon, M.size(20), { contentDescription: says }));

widget = {
  initialState: { fen: START, me: "w", log: [], sel: null, off: false, prev: null, list: {} },
  leftOut: { small: ["side", "pick"], wide: ["side", "pick", "list"], tall: ["side", "pick", "list"], large: ["list"] },
  actions: {
    pick(ctx, a) { ctx.state.sel = ctx.state.sel === a.q ? null : a.q; },
    async go(ctx, a) { const s = ctx.state, g = read(s), m = g.moves.find(x => code(x) === a.m); if (m === undefined || !g.mine || g.end) return; push(s, m); s.list = {}; await reply(s); },
    undo(ctx) { const s = ctx.state; if (s.log.some(x => x.f.split(" ")[1] === s.me)) { let x; do { x = s.log.pop(); s.fen = x.f; } while (x.f.split(" ")[1] !== s.me); } else if (s.prev) { Object.assign(s, s.prev); s.prev = null; } s.sel = null; },
    async again(ctx) { fresh(ctx.state, ctx.state.me); await reply(ctx.state); },
    async side(ctx) { fresh(ctx.state, ctx.state.me === "w" ? "b" : "w"); await reply(ctx.state); },
    list(ctx) { ctx.state.list[ctx.size] = !ctx.state.list[ctx.size]; },
  },
  render(ctx) {
    const s = ctx.state, W = ctx.width, H = ctx.height, f = ctx.size, E = W < 150 || H < 130 ? 16 : 20, g = read(s), b = g.p.b, flip = s.me === "b", last = s.log.at(-1)?.m, can = g.mine && !g.end;
    const back = s.log.some(x => x.f.split(" ")[1] === s.me) || !!s.prev, spot = i => (flip ? 119 - i : i), xy = q => { const i = spot(un(q)); return [(i & 7) * 45, (i >> 4) * 45]; };
    const mine = can ? g.moves : [], to = s.sel ? mine.filter(m => sq(m & 127) === s.sel) : [];
    const board = side => Canvas(M.size(side).clip(RoundedCornerShape(6)).semantics({ contentDescription: "Доска, " + g.says }), { viewport: [360, 360] }, d => {
      d.drawRect({ color: LIGHT, topLeft: Offset(0, 0), size: Size(360, 360) }); for (const i of DARKS) d.drawRect({ color: DARK, topLeft: Offset((i & 7) * 45, (i >> 3) * 45), size: Size(45, 45) });
      const cell = (q, c) => { const [x, y] = xy(q); d.drawRect({ color: c, topLeft: Offset(x, y), size: Size(45, 45) }); };
      if (last) for (const q of [last.slice(0, 2), last.slice(2, 4)]) cell(q, (un(q) + (un(q) >> 4)) & 1 ? LASTD : LAST);
      if (s.sel) cell(s.sel, "#FFD166");
      if (g.chk) cell(sq(g.p.k[g.p.t >> 3]), "#FF5A4D");
      for (let i = 0; i < 120; i++) if (!(i & 136) && b[i]) { const [x, y] = xy(sq(i)); d.translate(x, y, () => man(d, b[i], Math.min(1.5, side / 180))); }
      for (const m of to) { const q = m >> 7 & 127, [x, y] = xy(sq(q)); if (b[q]) d.drawCircle({ color: INK, radius: 19, center: Offset(x + 22.5, y + 22.5), style: Stroke({ width: 4 }) }); else d.drawCircle({ color: INK, radius: 8, center: Offset(x + 22.5, y + 22.5) }); }
    });
    // Живая доска: нажать можно свою фигуру и поле хода
    const live = c => { const movers = new Set(mine.map(m => m & 127)), goal = new Map(to.map(m => [m >> 7 & 127, m]));
      return CompositionLocalProvider(LocalLayoutDirection.provides(LayoutDirection.Ltr), Box(M.size(c * 8), board(c * 8), Column(M.size(c * 8), Array.from({ length: 8 }, (_, y) => Row(Array.from({ length: 8 }, (_, x) => { const i = spot(y * 16 + x), m = goal.get(i), v = b[i];
        return m === undefined && !movers.has(i) ? Spacer(M.size(c)) : Box(M.size(c).clickable(m === undefined ? action("pick", { q: sq(i) }) : action("go", { m: code(m) })).semantics({ contentDescription: m === undefined ? NAME[v & 7] + " " + sq(i) : "Пойти на " + sq(i) })); })))))); };
    const rows = [...mine].sort((x, y) => (b[y & 127] & 7) % 6 - (b[x & 127] & 7) % 6 || 0).filter(m => !s.sel || f !== "large" || sq(m & 127) === s.sel);
    // Список ходов: в узком месте 1 колонка, в широком сетка
    const list = (room, wide) => { const k = Math.max(1, Math.floor(room / (40 * Math.min(ctx.fontScale, 1.2)))), slim = wide < 110, grid = wide >= 210;
      const row = m => Row((grid ? M.fillMaxWidth().height(40) : M.fillMaxWidth().fillParentMaxHeight(1 / k)).clickable(action("go", { m: code(m) })).semantics({ contentDescription: NAME[b[m & 127] & 7] + " " + sq(m & 127) + " на " + sq(m >> 7 & 127) }), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(slim ? 4 : 8) },
        Canvas(M.size(slim ? 20 : 26), { viewport: [45, 45] }, d => man(d, b[m & 127])), say(sq(m & 127) + (b[m >> 7 & 127] ? "×" : "–") + sq(m >> 7 & 127), 15, FontWeight.Medium, K.ink));
      return grid ? Box(M.weight(1).fillMaxWidth(), LazyVerticalGrid(M.fillMaxWidth().height(k * 40), { columns: GridCells.Fixed(Math.floor(wide / 104)) }, items(rows, { key: code }, row))) : LazyColumn(M.weight(1).fillMaxWidth(), items(rows, { key: code }, row)); };
    const again = m => Button(m.height(40), { onClick: action("again"), shape: CircleShape, contentPadding: PaddingValues({ horizontal: 8 }) }, say("Ещё", 15, FontWeight.SemiBold));
    const undo = key("arrowBendUpLeft", "Вернуть ход", "undo", back), anew = key("arrowCounterClockwise", "Новая партия", "again", true, !!g.end);
    const done = Column(M.weight(1).fillMaxWidth(), { verticalArrangement: Arrangement.Center }, say(g.end ?? "", 17, FontWeight.Bold, K.ink, M, { maxLines: 3 }));
    const status = (m = M) => say(g.end ? "Партия" : g.says, 15, FontWeight.SemiBold, K.soft, m);
    const root = kid => MaterialTheme({ colorScheme: { primary: K.accent, onPrimary: K.onAccent } }, Surface({ color: K.ground, contentColor: K.ink }, kid));
    if (f === "small") {
      const side = Math.min(W - 2 * E, H - 2 * 16 - 48);
      const foot = text => Row(M.fillMaxWidth(), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(6) }, g.end ? again(M.weight(1)) : Button(M.weight(1).height(40), { onClick: action("list"), shape: CircleShape, contentPadding: PaddingValues({ horizontal: 4 }) }, say(text, 15, FontWeight.SemiBold)), undo);
      if (s.list.small && can) return root(Column(M.padding({ horizontal: E, top: 8, bottom: 12 }), Row(M.fillMaxWidth(), { verticalAlignment: middle }, say("Ходы", 15, FontWeight.SemiBold, K.soft, M.weight(1)), anew), list(H - 116, W - 2 * E), foot("Поле")));
      return root(Column(M.fillMaxSize().padding({ horizontal: E, top: 16, bottom: 12 }), { horizontalAlignment: Alignment.CenterHorizontally }, board(side), Spacer(M.weight(1)),
        foot(g.chk ? "Шах" : "Ходы")));
    }
    const less = Math.min(40, Math.floor((H - 28) / 2)), lil = [key("arrowBendUpLeft", "Вернуть ход", "undo", back, false, less), key("arrowCounterClockwise", "Новая партия", "again", true, !!g.end, less)];
    if (f === "wide" && H < 160) return root(Row(M.fillMaxSize().padding({ horizontal: E, vertical: 12 }), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(12) }, board(H - 24), g.end ? say(g.end, 15, FontWeight.Bold, K.ink, M.weight(1), { maxLines: 3 }) : Column(M.weight(1).fillMaxHeight(), list(H - 24, W - 2 * E - H - 34)), Column(M.fillMaxHeight(), { verticalArrangement: Arrangement.SpaceBetween }, lil[0], lil[1])));
    const keys = Row(M.fillMaxWidth(), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(8) }, undo, anew);
    if (f === "wide") { const side = Math.min(H - 2 * E, Math.round((W - 2 * E) * 0.5));
      return root(Row(M.fillMaxSize().padding(E), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(12) }, board(side), Column(M.weight(1).fillMaxHeight(), status(), g.end ? done : list(H - 2 * E - 62, W - 2 * E - side - 12), keys))); }
    const c = Math.floor(Math.min(W - 16, H - 76) / 8), room = H - c * 8 - 76;
    if (f === "tall" || c < 32) { const side = Math.min(W - 2 * E, H - 2 * E - 150);
      return root(Column(M.fillMaxSize().padding(E), { horizontalAlignment: Alignment.CenterHorizontally }, board(side), Spacer(M.height(8)), status(M.fillMaxWidth()), g.end ? done : list(H - 2 * E - side - 70, W - 2 * E), keys)); }
    const meta = s.off ? "Нет сети, бот слабее" : last && g.mine ? "Бот " + last.slice(0, 2) + " – " + last.slice(2, 4) : flip ? "Вы за чёрных" : "Вы за белых";
    return root(Column(M.fillMaxSize().padding({ horizontal: 8, top: 12, bottom: 8 }), { horizontalAlignment: Alignment.CenterHorizontally },
      Row(M.fillMaxWidth().height(56).padding({ start: 12 }), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(6) }, Column(M.weight(1), { verticalArrangement: Arrangement.spacedBy(2) }, say(g.says, 17, FontWeight.Bold, K.ink), say(meta, 13, FontWeight.Normal, K.soft)), undo, key("arrowsClockwise", "Сменить цвет", "side"), anew),
      live(c), room >= 60 ? (g.end ? Column(M.weight(1), { verticalArrangement: Arrangement.Center }, again(M)) : Column(M.weight(1).fillMaxWidth().padding({ horizontal: 12, top: 8 }), list(room - 8, W - 40))) : null));
  },
};
