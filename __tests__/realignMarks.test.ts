/**
 * Highlights follow their words when the text changes. The last test replays
 * a published Bible patch on the real chapters it touched.
 */
import AsyncStorage from '@react-native-async-storage/async-storage';
import fs from 'fs';
import path from 'path';
import {keepMarkedTexts, readMarksOn, writeMarks} from '../src/services/marksStorage';
import {buildChapterDisplay, type ChapterMark} from '../src/utils/chapterMarks';
import type {BibleVerse} from '../src/hooks/useBibleData';

const same = (t: string) => t;
const chapter = (...texts: string[]): BibleVerse[] =>
  texts.map((text, i) => ({id: i + 1, book_id: 1, chapter: 1, verse_number: i + 1, text}));
const displayOf = (verses: BibleVerse[]) => buildChapterDisplay(verses, same);
const markOn = (text: string, words: string): ChapterMark => ({
  id: words,
  start: text.indexOf(words),
  end: text.indexOf(words) + words.length,
  style: 'highlight',
  color: '#FFEB3B',
  createdAt: 'x',
});
const KEY = 'chapterMarks:1:1';

// What the marks on `words` cover once the chapter reads `after`.
const follow = async (before: BibleVerse[], after: BibleVerse[], words: string[]) => {
  const old = displayOf(before);
  await writeMarks(KEY, words.map(w => markOn(old.chapterText, w)), old);
  const now = displayOf(after);
  const marks = await readMarksOn(KEY, () => now, () => false);
  return marks.map(m => now.chapterText.slice(m.start, m.end));
};

beforeEach(() => AsyncStorage.clear());

test('a note asterisk added before or inside a highlight', async () => {
  const before = chapter('Ary nanao efoda izy', 'Dia nisaotra an’ireo izy');
  const after = chapter('Ary nanao efoda* izy', 'Dia nisaotra* an’ireo izy');
  expect(await follow(before, after, ['efoda', 'izy', 'Dia nisaotra an’ireo', 'ireo'])).toEqual([
    'efoda',
    'izy',
    'Dia nisaotra* an’ireo',
    'ireo',
  ]);
});

test('a corrected word stays highlighted whole, a removed one loses its highlight', async () => {
  const before = chapter('ny alona sy ny sis ary ny andro');
  const after = chapter('ny olona sy ny sisa ary ny');
  expect(await follow(before, after, ['alona', 'sis', 'andro'])).toEqual(['olona', 'sisa']);
});

test('the moved marks are stored, and nothing is written when the text is the same', async () => {
  await follow(chapter('A b c'), chapter('A x b c'), ['c']);
  const stored = JSON.parse((await AsyncStorage.getItem(KEY))!);
  expect(stored[0].start).toBe(6);

  const write = AsyncStorage.multiSet as jest.Mock;
  write.mockClear();
  const again = await readMarksOn(KEY, () => displayOf(chapter('A x b c')), () => false);
  expect(again).toEqual(stored);
  expect(write).not.toHaveBeenCalled();
});

test('marks from before the text was kept take it from the database, once', async () => {
  const before = chapter('Ary hoy izy', 'Dia lasa');
  const mark = markOn(displayOf(before).chapterText, 'lasa');
  await AsyncStorage.setItem(KEY, JSON.stringify([mark]));

  const query = jest.fn(() => before);
  await keepMarkedTexts('bible', use => use(query));
  await keepMarkedTexts('bible', use => use(query));
  expect(query).toHaveBeenCalledTimes(1);

  const now = displayOf(chapter('Ary hoy* izy', 'Dia lasa'));
  const [moved] = await readMarksOn(KEY, () => now, () => false);
  expect(now.chapterText.slice(moved.start, moved.end)).toBe('lasa');
});

test('a real patch: every word of the chapters it changed keeps its own highlight', async () => {
  const {DatabaseSync} = require('node:sqlite');
  const db = new DatabaseSync(path.join(__dirname, '../assets/data/dev/BibleMG65.db'), {readOnly: true});
  const patch = JSON.parse(
    fs.readFileSync(path.join(__dirname, '../docs/patches/bible/20261241.json'), 'utf8'),
  );
  const rows = db.prepare(
    'SELECT id, book_id, chapter, verse_number, text, title FROM Verses WHERE book_id = ? AND chapter = ? ORDER BY verse_number',
  );
  const keys = [...new Set<string>(patch.verses.map((v: any) => `${v.book_id}:${v.chapter}`))];
  let checked = 0;
  for (const k of keys.slice(0, 60)) {
    const after = displayOf(rows.all(...k.split(':').map(Number)));
    const word = /[A-Za-zÀ-ÿ]+/g;
    // The chapter without the asterisks the notes left in the verses.
    const plain = (t: string) => t.replace(/\*/g, '');
    let cursor = 0;
    const verses = after.verses.map(v => {
      const text = plain(v.displayText);
      const span = {verseId: v.verseId, verseNumber: v.verseNumber, start: cursor, end: cursor + text.length};
      cursor = span.end + 1;
      return {text, span};
    });
    const before = {
      ...after,
      chapterText: verses.map(v => v.text).join('\n'),
      verseSpans: verses.map(v => v.span),
    };
    const words = [...before.chapterText.matchAll(word)];
    await writeMarks(KEY, words.map((w, i) => ({
      id: String(i), start: w.index!, end: w.index! + w[0].length, style: 'bold', createdAt: 'x',
    })), before);
    const moved = await readMarksOn(KEY, () => after, () => false);
    expect(moved.map(m => after.chapterText.slice(m.start, m.end))).toEqual(words.map(w => w[0]));
    expect(moved.map(m => m.start)).toEqual([...after.chapterText.matchAll(word)].map(w => w.index));
    checked += after.chapterText === before.chapterText ? 0 : 1;
  }
  db.close();
  expect(checked).toBeGreaterThan(30);
});
