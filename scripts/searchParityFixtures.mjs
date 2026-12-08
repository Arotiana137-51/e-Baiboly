// Expected search results for the Ancien app's Java search (Search.java).
//
// Runs what useBibleSearch.ts and useHymnSearch.ts run — the same SQL, the
// RN query builders from src/utils (searchNormalize.ts, searchSynonyms.ts),
// FTS5 and bm25 — on the RN databases in assets/data/dev, and writes the
// results to android-legacy/app/src/test/resources/search-parity.txt. The
// JVM test SearchParityTest checks the Java search finds the same, in the
// same order, on the Ancien databases (dist/legacy-db).
//
//   node --experimental-strip-types scripts/searchParityFixtures.mjs
//
// Keep the SQL below in step with the hooks when they change.
import {DatabaseSync} from 'node:sqlite';
import {writeFileSync, mkdirSync} from 'node:fs';
import {dirname, join} from 'node:path';
import {fileURLToPath, pathToFileURL} from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const N = await import(pathToFileURL(join(root, 'src/utils/searchNormalize.ts')).href);
const S = await import(pathToFileURL(join(root, 'src/utils/searchSynonyms.ts')).href);

const runner = path => {
  const db = new DatabaseSync(path, {readOnly: true});
  const run = async (sql, params) => ({rows: db.prepare(sql).all(...params)});
  return {executeQuerySilent: run, executeQuery: run};
};
const bibleDb = runner(join(root, 'assets/data/dev/BibleMG65.db'));
const hymnsDb = runner(join(root, 'assets/data/dev/Hymns.db'));

// ---- useBibleSearch.ts searchBible (FTS path) ----
const BIBLE_SQL = `
  SELECT v.book_id, b.name as book_name, b.testament as testament, v.chapter, v.verse_number, v.text,
         bm25(VersesFts) as score
  FROM VersesFts f JOIN Verses v ON v.id = f.rowid JOIN Books b ON b.id = v.book_id
  WHERE VersesFts MATCH ? ORDER BY score ASC`;

async function searchBible(query, matchWholeWord) {
  const normalized = N.normalizeForFtsQuery(query);
  if (!normalized) return [];
  const param = matchWholeWord ? `"${normalized}"` : N.makeFtsPrefixQuery(normalized, S.expandJesusToken);
  let rows = (await bibleDb.executeQuerySilent(BIBLE_SQL, [param])).rows;
  if (rows.length === 0 && !matchWholeWord && normalized.length >= 3) {
    const corrected = await correct(bibleDb, normalized);
    if (corrected) {
      rows = (await bibleDb.executeQuerySilent(BIBLE_SQL, [N.makeFtsPrefixQuery(corrected, S.expandJesusToken)])).rows;
    }
  }
  const byBook = new Map();
  for (const row of rows) {
    const e = byBook.get(row.book_id);
    if (!e) byBook.set(row.book_id, {book: row.book_id, count: 1, chapter: row.chapter, verse: row.verse_number, score: row.score});
    else {
      e.count += 1;
      if (row.score < e.score) Object.assign(e, {chapter: row.chapter, verse: row.verse_number, score: row.score});
    }
  }
  return [...byBook.values()].sort((a, b) => a.score - b.score).map(({book, count, chapter, verse}) => [book, count, chapter, verse]);
}

// ---- getVersesForBook (FTS path) ----
const BOOK_SQL = `
  SELECT v.chapter, v.verse_number FROM VersesFts f JOIN Verses v ON v.id = f.rowid
  WHERE VersesFts MATCH ? AND v.book_id = ? ORDER BY v.chapter, v.verse_number`;

async function versesOfBook(bookId, query, matchWholeWord) {
  const normalized = N.normalizeForFtsQuery(query);
  if (!normalized) return [];
  const param = matchWholeWord ? `"${normalized}"` : N.makeFtsPrefixQuery(normalized, S.expandJesusToken);
  let rows = (await bibleDb.executeQuerySilent(BOOK_SQL, [param, bookId])).rows;
  if (rows.length === 0 && !matchWholeWord && normalized.length >= 3) {
    const corrected = await correct(bibleDb, normalized);
    if (corrected) rows = (await bibleDb.executeQuerySilent(BOOK_SQL, [N.makeFtsPrefixQuery(corrected, S.expandJesusToken), bookId])).rows;
  }
  return rows.map(r => [r.chapter, r.verse_number]);
}

async function correct(db, normalized) {
  return N.correctQueryViaVocabulary(db, normalized);
}

// ---- useHymnSearch.ts searchHymns (FTS path) ----
const wholeWordHymns = normalized => {
  const tokens = normalized.split(/\s+/).filter(Boolean);
  if (tokens.length === 0) return '';
  const phrases = new Set([`"${tokens.join(' ')}"`]);
  if (S.containsJesusNameVariant(normalized)) {
    for (const variant of S.JESUS_VARIANTS) {
      phrases.add(`"${tokens.map(t => (S.looksLikeJesusPrefix(t) ? variant : t)).join(' ')}"`);
    }
  }
  const list = [...phrases].filter(Boolean);
  return list.length === 1 ? list[0] : list.join(' OR ');
};

const HYMN_SQL = `
  SELECT id, number, category, title, authors, matched_verse, verse_number, MIN(score) as score
  FROM (
    SELECT h.id, h.number, h.category, h.title, h.authors, v.text as matched_verse, v.verse_number,
           bm25(HymnVersesFts) as score
    FROM HymnVersesFts f JOIN HymnVerses v ON v.rowid = f.rowid JOIN Hymns h ON h.id = v.hymn_id
    WHERE HymnVersesFts MATCH ?
    UNION ALL
    SELECT h.id, h.number, h.category, h.title, h.authors, NULL as matched_verse, NULL as verse_number,
           bm25(HymnsFts) - 1000 as score
    FROM HymnsFts hf JOIN Hymns h ON h.id = hf.hymn_id
    WHERE HymnsFts MATCH ?
  )
  GROUP BY id, verse_number
  ORDER BY score ASC`;

async function searchHymns(query, matchWholeWord) {
  const normalized = N.normalizeForFtsQuery(query);
  if (!normalized) return [];
  const param = matchWholeWord ? wholeWordHymns(normalized) : N.makeFtsPrefixQuery(normalized, S.expandJesusToken);
  let rows = (await hymnsDb.executeQuerySilent(HYMN_SQL, [param, param])).rows;
  if (rows.length === 0 && !matchWholeWord && normalized.length >= 3) {
    const corrected = await correct(hymnsDb, normalized);
    if (corrected) {
      const p = N.makeFtsPrefixQuery(corrected, S.expandJesusToken);
      rows = (await hymnsDb.executeQuerySilent(HYMN_SQL, [p, p])).rows;
    }
  }
  const found = new Set(rows.map(r => r.id));
  if (!matchWholeWord && found.size < 5) {
    const near = await N.makeNearMatchQuery(hymnsDb, normalized, S.expandJesusToken);
    if (near) {
      const loose = (await hymnsDb.executeQuerySilent(HYMN_SQL, [near, near])).rows;
      const tg = N.generateTrigrams(normalized);
      const best = new Map();
      for (const row of loose) {
        if (found.has(row.id)) continue;
        const score = N.trigramOverlapScore(tg, N.normalizeForFtsContent(row.matched_verse ?? row.title ?? ''));
        if (score >= 0.6 && score > (best.get(row.id)?.score ?? 0)) best.set(row.id, {row, score});
      }
      rows = [...rows, ...[...best.values()].sort((a, b) => b.score - a.score).slice(0, 10).map(n => n.row)];
    }
  }
  const byHymn = new Map();
  for (const row of rows) {
    const has = row.matched_verse !== null && row.matched_verse !== undefined;
    const e = byHymn.get(row.id);
    if (!e) byHymn.set(row.id, {id: row.id, verses: has ? [row.verse_number] : [], first: has ? row.verse_number : null});
    else if (has) {
      e.verses.push(row.verse_number);
      if (e.first === null) e.first = row.verse_number;
    }
  }
  return [...byHymn.values()].map(h => [h.id, h.first, h.verses.sort((a, b) => a - b)]);
}

// Queries: common words, the name of Jesus, typos and glued elisions, single
// letters, whole words, and hymn lines typed from memory.
const QUERIES = [
  'fitiavana', 'Andriamanitra', 'Jesosy', 'Jesoa', 'jeso', 'Jesosy Kristy', 'fiainana mandrakizay',
  'aminny', 'fitiavnaa', 'mpiandry', 'ô', 'o', 'a b', 'tia', 'TOMPO ô!', "amin'ny lanitra",
  'masina indrindra', 'ry Jeso malala', 'andriananahary masina', 'zanahary', 'fanahy masina',
  'tsy misy', 'mahery', 'fifaliana lehibe', 'vavaka', 'hira', 'xyzq', 'loharanon', 'andriaman',
  'izao tontolo izao', 'ilay mpamonjy', 'mandrosoa', 'hosana',
];
const WHOLE = ['tia', 'Jesosy', 'fitiavana', 'masina indrindra', 'o'];
const BOOK_QUERIES = [[19, 'fitiavana'], [43, 'Jesosy'], [1, 'aminny'], [46, 'tia']];

const out = {bible: [], hymns: [], books: []};
for (const q of QUERIES) {
  out.bible.push({query: q, whole: false, results: await searchBible(q, false)});
  out.hymns.push({query: q, whole: false, results: await searchHymns(q, false)});
}
for (const q of WHOLE) {
  out.bible.push({query: q, whole: true, results: await searchBible(q, true)});
  out.hymns.push({query: q, whole: true, results: await searchHymns(q, true)});
}
for (const [book, q] of BOOK_QUERIES) {
  out.books.push({book, query: q, whole: false, results: await versesOfBook(book, q, false)});
  out.books.push({book, query: q, whole: true, results: await versesOfBook(book, q, true)});
}
// ---- searchHighlight.ts: the words lit up in a result ----
// On the best verse of the first books found for each query, plus a few
// hand-picked lines (accents, punctuation, the name of Jesus).
const H = await import(pathToFileURL(join(root, 'src/utils/searchHighlight.ts')).href);
const verseText = (book, chapter, verse) =>
  bibleDb.executeQuerySilent('SELECT text FROM Verses WHERE book_id = ? AND chapter = ? AND verse_number = ?', [book, chapter, verse]);
const highlights = [];
const addHighlight = (text, query, whole) => {
  const flat = text.replace(/[\t\n\r]/g, ' ');
  const ranges = H.findHighlightRanges(flat, H.normalizeForHighlight(query), whole);
  highlights.push({text: flat, query, whole, results: ranges.map(r => [r.start, r.end])});
};
for (const c of out.bible) {
  for (const [book, , chapter, verse] of c.results.slice(0, 2)) {
    const {rows} = await verseText(book, chapter, verse);
    if (rows.length) addHighlight(rows[0].text, c.query, c.whole);
  }
}
for (const [text, query] of [
  ['Ô ry Jeso malala ô! Jesosy Kristy Tompo', 'ry jeso'],
  ['TOMPO ô! mihainoa ahy, Tompo.', 'TOMPO ô!'],
  ["Fitiavan'Andriamanitra sy ny fitiavana", "fitiavana"],
  ["amin'ny lanitra sy amin'ny tany", "amin'ny"],
  ['Àry nàhita azy Izy, ka hoy Izy: Hosana!', 'ary hosana'],
]) {
  addHighlight(text, query, false);
  addHighlight(text, query, true);
}

// One line per query, tab-separated: kind, whole word (0/1), book (books
// only), query, then the results joined by ";" with their fields joined by ",".
const lines = ['# Generated by scripts/searchParityFixtures.mjs from the RN databases. Do not edit.'];
const cell = r => r.map(x => (Array.isArray(x) ? x.join(' ') : x ?? '')).join(',');
for (const c of out.bible) lines.push(['bible', c.whole ? 1 : 0, '', c.query, c.results.map(cell).join(';')].join('\t'));
for (const c of out.hymns) lines.push(['hymns', c.whole ? 1 : 0, '', c.query, c.results.map(cell).join(';')].join('\t'));
for (const c of out.books) lines.push(['book', c.whole ? 1 : 0, c.book, c.query, c.results.map(cell).join(';')].join('\t'));
// Highlights: the text in the book column, the ranges as start,end.
for (const c of highlights) lines.push(['highlight', c.whole ? 1 : 0, c.text, c.query, c.results.map(cell).join(';')].join('\t'));
const file = join(root, 'android-legacy/app/src/test/resources/search-parity.txt');
mkdirSync(dirname(file), {recursive: true});
writeFileSync(file, lines.join('\n') + '\n');
console.log(`wrote ${file}: ${out.bible.length} Bible, ${out.hymns.length} hymn, ${out.books.length} book queries, ${highlights.length} highlights`);
