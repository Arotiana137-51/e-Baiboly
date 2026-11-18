import fs from 'fs';
import path from 'path';
import {parseYamlHymns} from '../scripts/source-data/hymns/loaders/yamlHymnLoader';

// Slips the 2026-11 text check removed: spaces before punctuation, marks glued
// to the next word, apostrophes cut off from their word, accents stored as a
// separate mark, a broken hyphen, a footnote opened inside another. Readers
// report each of them, so this keeps them out of later edits.

type Text = {ref: string; text: string};

const BIBLE_DIR = path.join(__dirname, '..', 'scripts', 'source-data', 'bible', 'Yaml_Zo_Source');
const HYMNS_DIR = path.join(__dirname, '..', 'scripts', 'source-data', 'hymns');

// verse_text and quoted titles are one single-quoted YAML line each; a value
// that wraps (Apokalypsy 20:2 did) shows a double space in the reader.
const bibleTexts = (): {texts: Text[]; wrapped: string[]} => {
  const texts: Text[] = [];
  const wrapped: string[] = [];
  for (const file of fs.readdirSync(BIBLE_DIR).filter(f => f.startsWith('bible_verse_'))) {
    let key = '';
    for (const line of fs.readFileSync(path.join(BIBLE_DIR, file), 'utf8').split(/\r?\n/)) {
      if (line.startsWith('mg1865::')) key = line.replace(/^mg1865::mg_|:$/g, '');
      const m = /^ {2}verse_(text|title): '(.*)'$/.exec(line);
      if (m) texts.push({ref: `${key} ${m[1]}`, text: m[2].replace(/''/g, "'")});
      else if (line.startsWith("  verse_text: '")) wrapped.push(key);
    }
  }
  return {texts, wrapped};
};

const hymnTexts = (): Text[] => {
  const texts: Text[] = [];
  for (const file of ['01_fihirana_ffpm.json', '02_fihirana_fanampiny.json', '03_antema.json']) {
    const data = JSON.parse(fs.readFileSync(path.join(HYMNS_DIR, file), 'utf8')) as Record<
      string,
      {lohateny?: string; hira: {andininy: number; tononkira: string}[]}
    >;
    for (const [id, hymn] of Object.entries(data)) {
      texts.push({ref: `${id} title`, text: hymn.lohateny ?? ''});
      for (const v of hymn.hira) texts.push({ref: `${id}:${v.andininy}`, text: v.tononkira});
    }
  }
  const yaml = fs.readFileSync(path.join(HYMNS_DIR, 'song_song_fifohazana.yaml'), 'utf8');
  for (const hymn of parseYamlHymns(yaml, 'fifohazana')) {
    texts.push({ref: `${hymn.id} title`, text: hymn.title});
    for (const v of hymn.verses) texts.push({ref: `${hymn.id}:${v.number}`, text: v.text});
  }
  return texts;
};

const COMMON: [string, RegExp][] = [
  ['two spaces inside a line', /\S {2,}\S/],
  ['stray character (¬, tab, no-break or invisible space)', /[¬\t ­​-‍﻿]/],
];

const BIBLE_ONLY: [string, RegExp][] = [
  ['space before a mark', / [,;:!?]|(?<!\.) \.(?!\.)/],
  ['mark glued to the next word', /[,;!?](?=\p{L})|(?<!\d):(?=\p{L})/u],
  ['apostrophe cut off from its word', /\p{L}[nkr] '\p{L}|\p{L}[nkr]' \p{L}/u],
  ['footnote opened inside another', /\[\*[^\]]*\[\*/],
  ['doubled period', /(?<!\.)\.\.(?!\.)/],
];

const offenders = (texts: Text[], re: RegExp) => texts.filter(t => re.test(t.text)).map(t => t.ref);

describe('Bible text', () => {
  const {texts, wrapped} = bibleTexts();

  test('every verse is read', () => {
    expect(texts.filter(t => t.ref.endsWith('text')).length).toBe(31099);
    expect(wrapped).toEqual([]);
  });

  test.each([...COMMON, ...BIBLE_ONLY])('no %s', (_name, re) => {
    expect(offenders(texts, re)).toEqual([]);
  });

  test('accents are single characters (NFC)', () => {
    expect(texts.filter(t => t.text !== t.text.normalize('NFC')).map(t => t.ref)).toEqual([]);
  });
});

describe('Hymn text', () => {
  const texts = hymnTexts();

  test.each(COMMON)('no %s', (_name, re) => {
    expect(offenders(texts, re)).toEqual([]);
  });

  test('accents are single characters (NFC)', () => {
    expect(texts.filter(t => t.text !== t.text.normalize('NFC')).map(t => t.ref)).toEqual([]);
  });
});
