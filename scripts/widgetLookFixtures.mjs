// The Ancien app's widget looks, from the RN code itself (WidgetLook.java).
//
// Loads src/theme/personalizationPalette.ts, src/utils/colorUtils.ts and the
// colour part of src/utils/shareCard.ts (its native imports dropped) from a
// temporary folder, then writes:
// - android-legacy/app/src/main/assets/palette.txt: the colour options in
//   their order ("P id hex name") and in the look picker's hue order
//   (byHue, "H hex");
// - android-legacy/app/src/main/res/values-v21/picker_accents.xml: a style per
//   colour, for the time picker (as scripts/generateAndroidThemeColors.js does
//   for the RN app: Android themes only take compiled colours);
// - android-legacy/app/src/test/resources/widget-look-parity.txt: for each
//   colour and preset look, lookForColor, widgetInk for each ink and
//   nightLook, which WidgetLookTest checks against the Java port.
//
//   node --experimental-strip-types scripts/widgetLookFixtures.mjs
import {mkdtempSync, readFileSync, writeFileSync, rmSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {dirname, join} from 'node:path';
import {fileURLToPath, pathToFileURL} from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const dir = mkdtempSync(join(tmpdir(), 'look-fixtures-'));
writeFileSync(join(dir, 'colorUtils.ts'), readFileSync(join(root, 'src/utils/colorUtils.ts'), 'utf8'));
writeFileSync(join(dir, 'personalizationPalette.ts'), readFileSync(join(root, 'src/theme/personalizationPalette.ts'), 'utf8'));
const share = readFileSync(join(root, 'src/utils/shareCard.ts'), 'utf8')
  .split('\n')
  .filter(line => !/^import .* from '(react-native|\.\.\/hooks|\.\/chapterMarks)/.test(line))
  .join('\n')
  .replace("from './colorUtils'", "from './colorUtils.ts'");
writeFileSync(join(dir, 'shareCard.ts'), share);
const P = await import(pathToFileURL(join(dir, 'personalizationPalette.ts')).href);
const C = await import(pathToFileURL(join(dir, 'colorUtils.ts')).href);
const S = await import(pathToFileURL(join(dir, 'shareCard.ts')).href);
rmSync(dir, {recursive: true, force: true});

const options = P.PRIMARY_COLOR_OPTIONS;
const palette = [
  ...options.map(o => `P ${o.id} ${o.hex} ${o.name}`),
  ...[...options].sort((a, b) => C.byHue(a.hex, b.hex)).map(o => `H ${o.hex}`),
];
writeFileSync(join(root, 'android-legacy/app/src/main/assets/palette.txt'), palette.join('\n') + '\n');

writeFileSync(
  join(root, 'android-legacy/app/src/main/res/values-v21/picker_accents.xml'),
  [
    '<?xml version="1.0" encoding="utf-8"?>',
    '<!-- Written by scripts/widgetLookFixtures.mjs: do not edit by hand. -->',
    '<resources>',
    ...options.map(
      o => `    <style name="PickerAccent_${o.id}"><item name="android:colorAccent">${o.hex}</item></style>`,
    ),
    '</resources>',
    '',
  ].join('\n'),
);

const show = l => `${l.background} ${l.text} ${l.accent}`;
const lines = [];
const looks = [...options.map(o => S.lookForColor(o.hex)), ...S.PRESET_LOOKS];
for (const o of options) lines.push(`C ${o.hex} ${show(S.lookForColor(o.hex))}`);
for (const look of looks) {
  for (const ink of ['auto', 'white', 'dark']) lines.push(`I ${show(look)} ${ink} ${show(S.widgetInk(look, ink))}`);
  lines.push(`N ${show(look)} ${show(S.nightLook(look))}`);
}
writeFileSync(join(root, 'android-legacy/app/src/test/resources/widget-look-parity.txt'), lines.join('\n') + '\n');
console.log(`${options.length} colours, ${lines.length} look lines`);
