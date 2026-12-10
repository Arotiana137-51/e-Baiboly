// Long texts of the RN screens, written as assets of the Ancien app so they
// are never copied by hand: the privacy policy (PrivacyPolicyScreen.tsx), in
// Malagasy then English, a line "=====" between the two; and the tutorials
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
const mg = lines('policyTextMg');
const en = lines('policyTextEn');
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
