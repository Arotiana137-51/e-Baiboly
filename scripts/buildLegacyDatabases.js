#!/usr/bin/env node
/**
 * Builds the Bible and Hymns databases for e-Baiboly "Ancien", the native app
 * for Android 1.6 → 6.0 (see docs/legacy-parity.md).
 *
 *   yarn build:legacy-db   # after yarn build:database
 *
 * Reads assets/data/dev/{BibleMG65,Hymns}.db and writes dist/legacy-db/ (git
 * ignored, rebuilt at each release from the same sources, so a text fix
 * reaches every version at once).
 *
 * The oldest phones run SQLite 3.5.9 (Android 1.6), which can't read FTS5,
 * trigram tokenizers, WITHOUT ROWID tables or WAL files. So this keeps EVERY
 * regular table and row (verses, books, cross references, dictionary,
 * hymns, vocabulary), and replaces each FTS5 index by a plain table of the
 * same normalized text (normalizeForFtsContent, exactly as the RN build
 * indexes it). The Ancien app searches those with FTS3 where the phone has
 * it, LIKE otherwise, and redoes the trigram vocabulary match in Java.
 */

const fs = require('fs');
const path = require('path');
const sqlite3 = require('sqlite3');
const {
  normalizeForFtsContent,
  normalizeHymnAuthors,
  runAsync,
  allAsync,
  closeAsync,
} = require('./utils/buildDb');

const REPO_ROOT = path.resolve(__dirname, '..');
const SRC_DIR = path.join(REPO_ROOT, 'assets/data/dev');
const OUT_DIR = path.join(REPO_ROOT, 'dist/legacy-db');

// Lookups that would be full scans on an old phone.
const EXTRA_INDEXES = {
  'BibleMG65.db': [
    'CREATE INDEX idx_verses_chapter ON Verses(book_id, chapter)',
    // CrossReferences needs none: once WITHOUT ROWID is dropped (below), its
    // primary key becomes an index whose prefix is (from_book, from_chapter,
    // from_verse).
  ],
  'Hymns.db': ['CREATE INDEX idx_hymnverses_hymn ON HymnVerses(hymn_id)'],
};

// Plain tables standing in for the FTS5 indexes: [table, create, select, row -> values].
const PLAIN_TABLES = {
  'BibleMG65.db': [
    [
      'VersesPlain',
      'CREATE TABLE VersesPlain (id INTEGER PRIMARY KEY, text_plain TEXT NOT NULL)',
      'SELECT id, text FROM Verses ORDER BY id',
      r => [r.id, normalizeForFtsContent(String(r.text || ''))],
    ],
  ],
  'Hymns.db': [
    [
      'HymnsPlain',
      'CREATE TABLE HymnsPlain (hymn_id TEXT PRIMARY KEY, title_plain TEXT NOT NULL, authors_plain TEXT NOT NULL)',
      'SELECT id, title, authors FROM Hymns ORDER BY rowid',
      r => [
        r.id,
        normalizeForFtsContent(String(r.title || '')),
        normalizeForFtsContent(normalizeHymnAuthors(String(r.authors || ''))),
      ],
    ],
    [
      'HymnVersesPlain',
      'CREATE TABLE HymnVersesPlain (id INTEGER PRIMARY KEY, text_plain TEXT NOT NULL)',
      'SELECT id, text FROM HymnVerses ORDER BY id',
      r => [r.id, normalizeForFtsContent(String(r.text || ''))],
    ],
  ],
};

/** The table's CREATE statement, readable by SQLite 3.5 (no WITHOUT ROWID, 3.8.2+). */
const legacyCreate = sql => sql.replace(/\)\s*WITHOUT\s+ROWID\s*$/i, ')');

/** Regular tables to copy: not virtual, not an FTS shadow table, not sqlite_*. */
const copyableTables = rows => {
  const virtual = rows.filter(r => /^CREATE VIRTUAL TABLE/i.test(r.sql || '')).map(r => r.name);
  return rows.filter(
    r =>
      !r.name.startsWith('sqlite_') &&
      !virtual.includes(r.name) &&
      !virtual.some(v => r.name.startsWith(`${v}_`)),
  );
};

const openDb = file =>
  new Promise((resolve, reject) => {
    const db = new sqlite3.Database(file, e => (e ? reject(e) : resolve(db)));
  });

const insertAll = async (db, table, rows) => {
  if (!rows.length) return;
  const marks = `(${rows[0].map(() => '?').join(', ')})`;
  const stmt = db.prepare(`INSERT INTO ${table} VALUES ${marks}`);
  for (const values of rows) {
    await new Promise((res, rej) => stmt.run(values, e => (e ? rej(e) : res())));
  }
  await new Promise((res, rej) => stmt.finalize(e => (e ? rej(e) : res())));
};

const buildOne = async name => {
  const src = path.join(SRC_DIR, name);
  if (!fs.existsSync(src)) throw new Error(`${src} is missing: run yarn build:database first`);
  const out = path.join(OUT_DIR, name);
  fs.rmSync(out, {force: true});

  const db = await openDb(out);
  // Rollback journal, not WAL: SQLite before 3.7 can't open a WAL-mode file.
  await runAsync(db, 'PRAGMA journal_mode = DELETE');
  await runAsync(db, `ATTACH DATABASE '${src.replace(/'/g, "''")}' AS src`);
  const [{user_version: version}] = await allAsync(db, 'PRAGMA src.user_version');
  const master = await allAsync(db, "SELECT name, sql FROM src.sqlite_master WHERE type = 'table'");

  await runAsync(db, 'BEGIN');
  const counts = {};
  for (const {name: table, sql} of copyableTables(master)) {
    await runAsync(db, legacyCreate(sql));
    await runAsync(db, `INSERT INTO main."${table}" SELECT * FROM src."${table}"`);
    counts[table] = (await allAsync(db, `SELECT COUNT(*) AS n FROM main."${table}"`))[0].n;
  }
  for (const [table, create, select, toValues] of PLAIN_TABLES[name]) {
    await runAsync(db, create);
    const rows = await allAsync(db, select.replace(/FROM (\w+)/, 'FROM main.$1'));
    await insertAll(db, table, rows.map(toValues));
    counts[table] = rows.length;
  }
  for (const sql of EXTRA_INDEXES[name]) await runAsync(db, sql);
  await runAsync(db, 'COMMIT');
  await runAsync(db, 'DETACH DATABASE src');

  await runAsync(db, 'VACUUM');
  // Same content version as the RN databases, stamped after VACUUM.
  await runAsync(db, `PRAGMA user_version = ${Number(version)}`);
  await closeAsync(db);
  return {name, version, counts, bytes: fs.statSync(out).size};
};

const main = async () => {
  fs.mkdirSync(OUT_DIR, {recursive: true});
  const results = [];
  for (const name of ['BibleMG65.db', 'Hymns.db']) results.push(await buildOne(name));
  for (const r of results) {
    console.log(`${r.name}  v${r.version}  ${(r.bytes / 1048576).toFixed(1)} MB`);
    Object.entries(r.counts).forEach(([t, n]) => console.log(`  ${t}: ${n}`));
  }
  return results;
};

if (require.main === module) {
  main().catch(e => {
    console.error(`build:legacy-db: ${e.message}`);
    process.exit(1);
  });
}

module.exports = {main, copyableTables, legacyCreate, OUT_DIR};
