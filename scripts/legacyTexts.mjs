// Long texts of the RN screens, written as assets of the Ancien app so they
// are never copied by hand: the privacy policy (PrivacyPolicyScreen.tsx), in
// Malagasy then English, a line "=====" between the two.
//
//   node scripts/legacyTexts.mjs
import {readFileSync, writeFileSync} from 'node:fs';
import {dirname, join} from 'node:path';
import {fileURLToPath} from 'node:url';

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
console.log(`${mg.length} + ${en.length} lines`);
