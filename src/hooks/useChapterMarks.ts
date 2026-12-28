import {useCallback, useEffect, useMemo, useState} from 'react';
import {readMarks, readMarksOn, writeMarks} from '../services/marksStorage';
import {
  buildChapterDisplay,
  buildHymnDisplay,
  chapterMarksKey,
  HYMN_CHORUS_LABEL,
  hymnMarksKey,
  type ChapterDisplay,
  type ChapterMark,
} from '../utils/chapterMarks';
import type {BibleVerse} from './useBibleData';
import type {HymnVerse} from './useHymnsData';

const isMark = (m: any): m is ChapterMark =>
  m &&
  typeof m.id === 'string' &&
  typeof m.start === 'number' &&
  typeof m.end === 'number' &&
  typeof m.style === 'string' &&
  m.end > m.start &&
  (m.note === undefined || typeof m.note === 'string');

// Notes now live in NotesContext. Old 'note' marks still in this storage are
// hidden here and kept on every write, so only the one-shot migration
// (utils/legacyNotes.ts) ever removes them.
const isLegacyNoteMark = (m: any): boolean => !!m && m.style === 'note';

const NO_MARKS: ChapterMark[] = [];

// Marks for one Bible chapter or one hymn, keyed by storage key. `display`
// builds the text on screen, null until it is this key's: marks are only read
// or written against the text they belong to.
const useMarksForKey = (key: string | null, display: (() => ChapterDisplay) | null) => {
  const [loaded, setLoaded] = useState<{key: string; marks: ChapterMark[]} | null>(null);

  useEffect(() => {
    if (key == null || !display) return;
    // A load for a chapter already left never lands on the next one.
    let cancelled = false;
    (async () => {
      let marks: ChapterMark[] = [];
      try {
        marks = await readMarksOn(key, display, () => cancelled);
      } catch (error) {
        console.error('Error loading chapter marks:', error);
      }
      if (!cancelled) {
        setLoaded({key, marks: marks.filter(m => isMark(m) && !isLegacyNoteMark(m))});
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [key, display]);

  const setAllMarks = useCallback(
    async (next: ChapterMark[]) => {
      if (key == null || !display) return;
      setLoaded({key, marks: next});
      try {
        const legacyNotes = (await readMarks(key)).filter(isLegacyNoteMark);
        await writeMarks(
          key,
          [...next.filter(m => !isLegacyNoteMark(m)), ...legacyNotes],
          display(),
        );
      } catch (error) {
        console.error('Error saving chapter marks:', error);
      }
    },
    [key, display],
  );

  return {marks: loaded && loaded.key === key ? loaded.marks : NO_MARKS, setAllMarks};
};

export const useChapterMarks = (
  bookId: number | null,
  chapter: number | null,
  verses: BibleVerse[],
  transformText: (text: string) => string,
) => {
  const ready =
    verses.length > 0 && verses[0].book_id === bookId && verses[0].chapter === chapter;
  const display = useMemo(
    () => (ready ? () => buildChapterDisplay(verses, transformText) : null),
    [ready, verses, transformText],
  );
  return useMarksForKey(
    bookId == null || chapter == null ? null : chapterMarksKey(bookId, chapter),
    display,
  );
};

export const useHymnMarks = (hymnId: string | null, verses: HymnVerse[]) => {
  const ready = verses.length > 0 && verses[0].hymn_id === hymnId;
  const display = useMemo(
    () => (ready ? () => buildHymnDisplay(verses, HYMN_CHORUS_LABEL) : null),
    [ready, verses],
  );
  return useMarksForKey(hymnId ? hymnMarksKey(hymnId) : null, display);
};
