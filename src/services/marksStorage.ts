import AsyncStorage from '@react-native-async-storage/async-storage';
import type {BibleVerse} from '../hooks/useBibleData';
import type {HymnVerse} from '../hooks/useHymnsData';
import {
  buildChapterDisplay,
  buildHymnDisplay,
  HYMN_CHORUS_LABEL,
  type ChapterDisplay,
  type ChapterMark,
} from '../utils/chapterMarks';
import {getStoredJesusNameVariant, transformJesusName} from '../utils/jesusName';
import {markedVerses, realignMarks, type MarkedVerse} from '../utils/realignMarks';

// Marks as stored, and under "marksText:<their key>" the verses they touch as
// they read then (utils/realignMarks.ts).

const TEXT_PREFIX = 'marksText:';
const CHAPTER_KEY_RE = /^chapterMarks:(\d+):(\d+)$/;
const HYMN_KEY_RE = /^hymnMarks:(.+)$/;

const parseList = <T>(raw: string | null | undefined): T[] => {
  try {
    const parsed: unknown = raw ? JSON.parse(raw) : [];
    return Array.isArray(parsed) ? (parsed as T[]) : [];
  } catch {
    return [];
  }
};

const hasRange = (m: any): m is ChapterMark =>
  !!m && typeof m.start === 'number' && typeof m.end === 'number';

export const readMarks = async (key: string): Promise<ChapterMark[]> =>
  parseList<ChapterMark>(await AsyncStorage.getItem(key));

// Both entries in one write, so marks and text never get out of step.
export const writeMarks = async (key: string, marks: ChapterMark[], display: ChapterDisplay) => {
  if (marks.length === 0) {
    await AsyncStorage.multiRemove([key, TEXT_PREFIX + key]);
    return;
  }
  await AsyncStorage.multiSet([
    [key, JSON.stringify(marks)],
    [TEXT_PREFIX + key, JSON.stringify(markedVerses(marks.filter(hasRange), display))],
  ]);
};

// The stored marks, moved with their words when `display` is no longer the
// text they were made on.
export const readMarksOn = async (
  key: string,
  display: () => ChapterDisplay,
  isCancelled: () => boolean,
): Promise<ChapterMark[]> => {
  const pairs = new Map(await AsyncStorage.multiGet([key, TEXT_PREFIX + key]));
  const marks = parseList<ChapterMark>(pairs.get(key)).filter(hasRange);
  if (marks.length === 0) return [];
  const today = display();
  const before = parseList<MarkedVerse>(pairs.get(TEXT_PREFIX + key));
  const moved = before.length > 0 ? realignMarks(marks, before, today) : marks;
  if (moved && !isCancelled()) await writeMarks(key, moved, today);
  return moved ?? marks;
};

type Query = (sql: string, params: unknown[]) => any[];

/**
 * Marks made before the app kept their text: takes it from the database on the
 * phone, before a newer one replaces it or a patch changes it. Costs one key
 * listing once every marked chapter has its text. Never throws.
 */
export const keepMarkedTexts = async (
  target: 'bible' | 'hymns',
  withDatabase: (readFrom: (query: Query) => Promise<void>) => Promise<void>,
): Promise<void> => {
  try {
    const keys = await AsyncStorage.getAllKeys();
    const known = new Set(keys);
    const re = target === 'bible' ? CHAPTER_KEY_RE : HYMN_KEY_RE;
    const missing = keys.filter(k => re.test(k) && !known.has(TEXT_PREFIX + k));
    if (missing.length === 0) return;
    const variant = await getStoredJesusNameVariant();
    await withDatabase(async query => {
      for (const key of missing) {
        const marks = (await readMarks(key)).filter(hasRange);
        const ids = re.exec(key)!.slice(1);
        const rows =
          target === 'bible'
            ? query('SELECT * FROM Verses WHERE book_id = ? AND chapter = ? ORDER BY verse_number', ids.map(Number))
            : query('SELECT * FROM HymnVerses WHERE hymn_id = ? ORDER BY verse_number', ids);
        if (marks.length === 0 || rows.length === 0) continue;
        const display =
          target === 'bible'
            ? buildChapterDisplay(rows as BibleVerse[], text => transformJesusName(text, variant))
            : buildHymnDisplay(rows as HymnVerse[], HYMN_CHORUS_LABEL);
        await AsyncStorage.setItem(TEXT_PREFIX + key, JSON.stringify(markedVerses(marks, display)));
      }
    });
  } catch (error) {
    console.warn(`[marks] could not keep the marked ${target} texts:`, error);
  }
};
