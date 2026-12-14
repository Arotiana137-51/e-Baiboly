// Long texts of the RN screens, written as assets of the Ancien app so they
// are never copied by hand: the privacy policy (PrivacyPolicyScreen.tsx), in
// Malagasy then English, a line "=====" between the two, with what is different
// in this app (ANCIEN below); and the tutorials
// (tutorials/registry.ts), with the steps of the phone's own text selection.
//
//   node --experimental-strip-types scripts/legacyTexts.mjs
import {mkdtempSync, readFileSync, rmSync, writeFileSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {dirname, join} from 'node:path';
import {fileURLToPath, pathToFileURL} from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const screen = readFileSync(join(root, 'src/screens/PrivacyPolicyScreen.tsx'), 'utf8');
const lines = name => {
  const from = screen.indexOf('return [', screen.indexOf(`const ${name} = useMemo`));
  const to = screen.indexOf('\n    ];', from);
  if (from < 0 || to < 0) throw new Error(`${name} not found`);
  // The array literal of the RN source itself, strings and comments only.
  return new Function(`${screen.slice(from, to)}\n];`)();
};

// What the Ancien app says on top of the RN text: the lines added after a line
// of it (or, as a string, put in its place), found by its first words, so a
// change there can't be missed.
// Malagasy wording to be checked by the owner.
const ANCIEN = {
  date: '2026-12-11',
  mg: {
    'Rindrankajy famakiana ny Baiboly': [
      '',
      "## Ho an'ny finday Android taloha",
      "- Natao ho an'ny finday Android 1.6 hatramin'ny 6.0 ity version ity.",
      "- Tsy tohanan'i Google intsony ireo Android ireo, fa izahay kosa mbola mikarakara sy manavao ny e-Baiboly ho azy ireo.",
    ],
    // The RN line said only the report button sends anything; crashes are sent too.
    '- Rehefa mampiasa ny teboka': [
      "- Rehefa mampiasa ny teboka \"Manao fitaterana izay diso\" ianao, dia mety halefan'ny rindrankajy any amin'ny \"developeur\" ny hevitrao. Isaorana mialoha noho izany ianao.",
      '- Raha mijanona tampoka (crash) ny rindrankajy, dia mety halefany ho azy any amin\'ny "developeur" ny antony teknika: ny version-ny e-Baiboly sy ny Android, ary ny toerana nisy ny olana ao amin\'ny programa. Tsy misy anarana na laharana finday ao.',
    ],
    '- Ny fitaterana dia natao': [
      "- Mba tsy hisy fitaterana be loatra indray mandeha, ny adiresy IP an'ny finday no ampiasain'ny \"endpoint\" hanisana ny fitaterana alefa ao anatin'ny 10 minitra. Tsy alefa miaraka amin'ny fitaterana io adiresy IP io.",
      '- Android 4.0 sy ny taloha kokoa: tsy mifandray amin\'ny Internet ny rindrankajy. Ny SMS na ny mailakao no mandefa ny fitaterana, ka ho hitan\'ny "developeur" ny laharanao na ny mailakao.',
    ],
    '- Ny données alefa': "- Manomboka amin'ny Android 4.1, ny données alefa ho an'ny fitaterana izay diso dia mandeha amin'ny alalan'ny HTTPS.",
    '- Ny fifandraisana Internet': [
      "- Raha manaiky ny version vaovao ianao, dia alain'ny rindrankajy amin'ny alalan'ny Cloudflare izy, hamarininy fa tsy niova, ary ny Android no mametraka azy.",
      "- Manomboka amin'ny Android 4.1, ny rindrankajy dia manontany ny tranonkalan'ny e-Baiboly (GitHub, na Cloudflare ho an'ny Android 4.1 hatramin'ny 4.4) raha misy fanitsiana lahatsoratra na version vaovao. Tsy asiana données momba anao izany.",
    ],
  },
  en: {
    'This app is a Bible and hymnal reader.': [
      '',
      '## For older Android phones',
      '- This version is made for phones running Android 1.6 to 6.0.',
      '- Google no longer supports these Android versions, but we still maintain and update e-Baiboly for them.',
    ],
    '- If you use the': [
      '- If the app crashes, it may send the technical cause to the developer by itself: the e-Baiboly and Android versions, and where in the program it happened. No name or phone number is included.',
    ],
    '- Issue reports are intended': [
      "- To stop floods of reports, the endpoint uses the IP address of your connection to count how many times reports are sent within 10 minutes. The IP address is not passed on with the report.",
      '- Android 4.0 and older: the app does not connect to the Internet. Your own SMS or e-mail carries the report, so the developer sees your phone number or e-mail address.',
    ],
    '- Data transmitted for reporting': '- From Android 4.1, data transmitted for reporting is sent over HTTPS.',
    '- Internet access may be used': [
      '- If you accept a new version, the app downloads it through Cloudflare, checks that it was not altered, and Android installs it.',
      '- From Android 4.1, the app asks the e-Baiboly site (GitHub, or Cloudflare on Android 4.1 to 4.4) whether there are text corrections or a new version. No data about you is added to these requests.',
    ],
  },
};
const ancien = (text, extra) => {
  const left = new Set(Object.keys(extra));
  const out = text.flatMap(line => {
    if (/^(Nohavaozina farany|Last updated): /.test(line)) return [line.replace(/[\d-]+$/, ANCIEN.date)];
    const key = [...left].find(start => line.startsWith(start));
    if (!key) return [line];
    left.delete(key);
    if (typeof extra[key] === 'string') return [extra[key]];
    const added = extra[key].filter(l => l === '' || !text.includes(l));
    return key === '- Rehefa mampiasa ny teboka' ? added : [line, ...added];
  });
  if (left.size > 0) throw new Error(`not in the RN text any more: ${[...left].join(' | ')}`);
  return out;
};
const mg = ancien(lines('policyTextMg'), ANCIEN.mg);
const en = ancien(lines('policyTextEn'), ANCIEN.en);
writeFileSync(
  join(root, 'android-legacy/app/src/main/assets/privacy-policy.txt'),
  [...mg, '=====', ...en].join('\n') + '\n',
);
console.log(`privacy policy: ${mg.length} + ${en.length} lines`);

const dir = mkdtempSync(join(tmpdir(), 'legacy-texts-'));
writeFileSync(
  join(dir, 'registry.ts'),
  readFileSync(join(root, 'src/tutorials/registry.ts'), 'utf8').replace(
    /import \{NATIVE_SELECTION\} from [^\n]+/,
    'const NATIVE_SELECTION = true;',
  ),
);
const {TUTORIALS} = await import(pathToFileURL(join(dir, 'registry.ts')).href);
rmSync(dir, {recursive: true, force: true});
writeFileSync(
  join(root, 'android-legacy/app/src/main/assets/tutorials.json'),
  JSON.stringify([...TUTORIALS].sort((a, b) => a.order - b.order), null, 1) + '\n',
);
console.log(`tutorials: ${TUTORIALS.map(tu => `${tu.id} ${tu.steps.length}`).join(', ')}`);
