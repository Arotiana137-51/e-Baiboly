import type {ChapterMark, VerseSpan} from './chapterMarks';

// Marks are offsets into the chapter text, and that text changes: OTA fixes, a
// newer bundled database, the Jesosy / Jesoa choice. So the verses a mark
// touches are kept next to the marks as they read when the marks were last
// right, and the marks follow their words when the text is no longer the same.
// Ported line for line in Marks.java; scripts/realignMarksFixtures.mjs keeps
// the two in step.

/** Verse number, where it started in the chapter text, and its words. */
export type MarkedVerse = [number, number, string];

type MarkedText = {
  chapterText: string;
  verseSpans: Pick<VerseSpan, 'verseNumber' | 'start' | 'end'>[];
};
type Gap = [oldStart: number, oldEnd: number, newStart: number, newEnd: number];

// Beyond this many token pairs the changed part counts as one replacement.
const MAX_PAIRS = 1000000;

export const markedVerses = (
  marks: Pick<ChapterMark, 'start' | 'end'>[],
  {chapterText, verseSpans}: MarkedText,
): MarkedVerse[] =>
  verseSpans
    .filter(s => marks.some(m => m.start <= s.end && m.end >= s.start))
    .map(s => [s.verseNumber, s.start, chapterText.slice(s.start, s.end)]);

// Whole words, and every other character on its own.
const tokenize = (text: string): string[] => text.match(/[0-9A-Za-z\u00C0-\u024F]+|[^]/g) ?? [];

const lengthOf = (tokens: string[], from: number, to: number): number => {
  let n = 0;
  for (let i = from; i < to; i += 1) n += tokens[i].length;
  return n;
};

// The stretches that differ between two versions of a verse, in order.
const diffGaps = (oldText: string, newText: string): Gap[] => {
  const a = tokenize(oldText);
  const b = tokenize(newText);
  let head = 0;
  while (head < a.length && head < b.length && a[head] === b[head]) head += 1;
  let aEnd = a.length;
  let bEnd = b.length;
  while (aEnd > head && bEnd > head && a[aEnd - 1] === b[bEnd - 1]) {
    aEnd -= 1;
    bEnd -= 1;
  }

  const n = aEnd - head;
  const m = bEnd - head;
  const width = m + 1;
  const compare = n * m <= MAX_PAIRS;
  // Longest common run of tokens from (i, j) to the end of the changed part.
  const common = compare ? new Uint16Array((n + 1) * width) : null;
  if (common) {
    for (let i = n - 1; i >= 0; i -= 1) {
      for (let j = m - 1; j >= 0; j -= 1) {
        common[i * width + j] =
          a[head + i] === b[head + j]
            ? common[(i + 1) * width + j + 1] + 1
            : Math.max(common[(i + 1) * width + j], common[i * width + j + 1]);
      }
    }
  }

  const gaps: Gap[] = [];
  let i = 0;
  let j = 0;
  let oldAt = lengthOf(a, 0, head);
  let newAt = oldAt;
  while (i < n || j < m) {
    if (common && i < n && j < m && a[head + i] === b[head + j]) {
      oldAt += a[head + i].length;
      newAt += b[head + j].length;
      i += 1;
      j += 1;
      continue;
    }
    const fromI = i;
    const fromJ = j;
    while ((i < n || j < m) && !(common && i < n && j < m && a[head + i] === b[head + j])) {
      if (j >= m || (i < n && (!common || common[(i + 1) * width + j] >= common[i * width + j + 1]))) {
        i += 1;
      } else {
        j += 1;
      }
    }
    const gap: Gap = [
      oldAt,
      oldAt + lengthOf(a, head + fromI, head + i),
      newAt,
      newAt + lengthOf(b, head + fromJ, head + j),
    ];
    gaps.push(gap);
    oldAt = gap[1];
    newAt = gap[3];
  }
  return gaps;
};

// Where an edge of a mark goes. Text added right at the edge stays out of the
// mark; a word replaced inside it stays in.
const moveEdge = (gaps: Gap[], at: number, isEnd: boolean): number => {
  let shift = 0;
  for (const [oldStart, oldEnd, newStart, newEnd] of gaps) {
    if (at < oldStart) break;
    if (at <= oldEnd) {
      if (oldStart === oldEnd) return isEnd ? newStart : newEnd;
      if (at === oldEnd) return newEnd;
      return newStart + Math.min(at - oldStart, newEnd - newStart);
    }
    shift = newEnd - oldEnd;
  }
  return at + shift;
};

/**
 * The marks on today's text, or null when nothing moved. A mark whose words are
 * all gone is dropped; one whose verse is unknown stays where it was.
 */
export const realignMarks = <T extends Pick<ChapterMark, 'start' | 'end'>>(
  marks: T[],
  before: MarkedVerse[],
  {chapterText, verseSpans}: MarkedText,
): T[] | null => {
  const now = new Map(
    verseSpans.map(s => [s.verseNumber, {start: s.start, text: chapterText.slice(s.start, s.end)}]),
  );
  const same = before.every(([number, start, text]) => {
    const verse = now.get(number);
    return !!verse && verse.start === start && verse.text === text;
  });
  if (same) return null;

  const gapsOf = new Map<number, Gap[]>();
  const move = (at: number, isEnd: boolean): number | null => {
    let found: MarkedVerse | null = null;
    for (const verse of before) {
      if (isEnd ? verse[1] < at : verse[1] <= at) found = verse;
    }
    if (!found || at > found[1] + found[2].length) return null;
    const verse = now.get(found[0]);
    if (!verse) return null;
    let gaps = gapsOf.get(found[0]);
    if (!gaps) {
      gaps = diffGaps(found[2], verse.text);
      gapsOf.set(found[0], gaps);
    }
    return verse.start + moveEdge(gaps, at - found[1], isEnd);
  };

  return marks.flatMap(m => {
    const start = move(m.start, false);
    const end = move(m.end, true);
    if (start == null || end == null) return [m];
    return end > start ? [{...m, start, end}] : [];
  });
};
