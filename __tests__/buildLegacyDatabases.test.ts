// e-Baiboly "Ancien" must hold every row the RN app has, in a file the
// SQLite of Android 1.6 (3.5.9) can open. Builds from assets/data/dev.
const fs = require('fs');
const path = require('path');
const sqlite3 = require('sqlite3');
const {main, legacyCreate, OUT_DIR} = require('../scripts/buildLegacyDatabases');

const SRC_DIR = path.join(__dirname, '../assets/data/dev');

const query = (file: string, sql: string): Promise<Array<Record<string, unknown>>> =>
  new Promise((resolve, reject) => {
    const db = new sqlite3.Database(file, sqlite3.OPEN_READONLY);
    db.all(sql, (e: Error | null, rows: Array<Record<string, unknown>>) => {
      db.close();
      return e ? reject(e) : resolve(rows);
    });
  });

describe('buildLegacyDatabases', () => {
  let results: Array<{name: string; counts: Record<string, number>}>;
  beforeAll(async () => {
    results = await main();
  }, 120000);

  it('turns a WITHOUT ROWID table into one old SQLite reads', () => {
    expect(legacyCreate('CREATE TABLE T (a, b, PRIMARY KEY (a, b)) WITHOUT ROWID')).toBe(
      'CREATE TABLE T (a, b, PRIMARY KEY (a, b))',
    );
  });

  it.each(['BibleMG65.db', 'Hymns.db'])('%s keeps every row of every regular table', async name => {
    const {counts} = results.find(r => r.name === name)!;
    for (const [table, n] of Object.entries(counts)) {
      if (table.endsWith('Plain')) continue;
      const [{c}] = await query(path.join(SRC_DIR, name), `SELECT COUNT(*) AS c FROM "${table}"`);
      expect([table, n]).toEqual([table, c]);
    }
  });

  it.each(['BibleMG65.db', 'Hymns.db'])('%s uses nothing SQLite 3.5 lacks', async name => {
    const file = path.join(OUT_DIR, name);
    const header = fs.readFileSync(file).subarray(0, 100);
    expect([header[18], header[19]]).toEqual([1, 1]); // rollback journal, not WAL
    const odd = await query(
      file,
      "SELECT name FROM sqlite_master WHERE sql LIKE '%VIRTUAL%' OR sql LIKE '%WITHOUT ROWID%'",
    );
    expect(odd).toEqual([]);
    const [{user_version: v}] = await query(file, 'PRAGMA user_version');
    const [{user_version: src}] = await query(path.join(SRC_DIR, name), 'PRAGMA user_version');
    expect(v).toBe(src);
  });

  it('indexes the plain text the way the RN app does (Jaona 3:16)', async () => {
    const [row] = await query(
      path.join(OUT_DIR, 'BibleMG65.db'),
      'SELECT p.text_plain FROM Verses v JOIN VersesPlain p USING (id) WHERE book_id = 43 AND chapter = 3 AND verse_number = 16',
    );
    expect(row.text_plain).toMatch(/^fa toy izao no nitiavan andriamanitra/);
  });
});
