// Expected results for the Ancien app's share card (ShareCard.java), from
// src/utils/shareCard.ts itself (its native imports dropped) and colorUtils.ts:
// lookForColor 'large' for each palette colour ("L hex background text accent
// shadow"), and cleanShareText on every stanza and verse that holds a "*"
// ("T" input, output; tabs and line ends escaped). Writes
// android-legacy/app/src/test/resources/share-card-parity.txt, which
// ShareCardTest checks.
//
//   node --experimental-strip-types scripts/shareCardFixtures.mjs
import {DatabaseSync} from 'node:sqlite';
import {mkdtempSync, readFileSync, rmSync, writeFileSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {dirname, join} from 'node:path';
import {fileURLToPath, pathToFileURL} from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const dir = mkdtempSync(join(tmpdir(), 'share-fixtures-'));
const copy = (from, name, edit = s => s) => writeFileSync(join(dir, name), edit(readFileSync(join(root, from), 'utf8')));
copy('src/utils/colorUtils.ts', 'colorUtils.ts');
copy('src/theme/personalizationPalette.ts', 'personalizationPalette.ts');
copy('src/utils/shareCard.ts', 'shareCard.ts', s =>
  s
    .split('\n')
    .filter(line => !/^import .* from '(react-native|\.\.\/hooks|\.\/chapterMarks)/.test(line))
    .join('\n')
    .replace("from './colorUtils'", "from './colorUtils.ts'"),
);
const P = await import(pathToFileURL(join(dir, 'personalizationPalette.ts')).href);
const S = await import(pathToFileURL(join(dir, 'shareCard.ts')).href);
rmSync(dir, {recursive: true, force: true});

const lines = P.PRIMARY_COLOR_OPTIONS.map(o => {
  const l = S.lookForColor(o.hex, 'large');
  return ['L', o.hex, l.background, l.text, l.accent, l.softShadow ? 1 : 0].join('\t');
});
const escape = s => s.replace(/\\/g, '\\\\').replace(/\t/g, '\\t').replace(/\r/g, '\\r').replace(/\n/g, '\\n');
const texts = (file, sql) => new DatabaseSync(join(root, 'assets/data/dev', file), {readOnly: true}).prepare(sql).all();
const all = [
  ...texts('Hymns.db', "SELECT text FROM HymnVerses WHERE text LIKE '%*%' ORDER BY rowid"),
  ...texts('BibleMG65.db', "SELECT text FROM Verses WHERE text LIKE '%*%' ORDER BY rowid LIMIT 400"),
];
for (const {text} of all) lines.push(`T\t${escape(text)}\t${escape(S.cleanShareText(text))}`);
writeFileSync(join(root, 'android-legacy/app/src/test/resources/share-card-parity.txt'), lines.join('\n') + '\n');
console.log(`${P.PRIMARY_COLOR_OPTIONS.length} colours, ${all.length} texts`);
