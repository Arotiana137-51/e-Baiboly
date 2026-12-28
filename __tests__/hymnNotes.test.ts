import {splitHymnNotes} from '../src/utils/hymnNotes';
import {buildHymnDisplay} from '../src/utils/chapterMarks';
import type {HymnVerse} from '../src/hooks/useHymnsData';

const stanza = (verse_number: number, text: string): HymnVerse => ({
  id: verse_number + 1,
  hymn_id: 'ffpm_1',
  verse_number,
  text,
  is_chorus: verse_number === 0,
});

describe('hymn meaning notes', () => {
  it('takes the notes off the end of the stanza and leaves the text as it was', () => {
    const text = 'Sy tretrika avokoa ;\nNy fonay. [*Dikany: « tretrika » : feno, voky tsara]';
    expect(splitHymnNotes(text)).toEqual({
      text: 'Sy tretrika avokoa ;\nNy fonay.',
      notes: ['Dikany: « tretrika » : feno, voky tsara'],
    });
  });

  it('leaves a stanza without notes alone, trailing spaces included', () => {
    const text = 'Sy nanome ny to, \nHanafaka ny olon\'ory';
    expect(splitHymnNotes(text)).toEqual({text, notes: []});
  });

  it('keeps every note, in order', () => {
    expect(splitHymnNotes('A\nB [*Dikany: un] [*Dikany: deux]').notes).toEqual([
      'Dikany: un',
      'Dikany: deux',
    ]);
  });

  it('moves no mark: the display and its spans are the same with or without notes', () => {
    const plain = [stanza(1, 'Andriamanitra ô\nTsilovy izahay'), stanza(2, 'Ka vimbino')];
    const noted = [
      stanza(1, 'Andriamanitra ô\nTsilovy izahay [*Dikany: « tsilovy » : jereo]'),
      stanza(2, 'Ka vimbino'),
    ];
    const a = buildHymnDisplay(plain, 'Refrain');
    const b = buildHymnDisplay(noted, 'Refrain');
    expect(b.chapterText).toBe(a.chapterText);
    expect(b.verseSpans).toEqual(a.verseSpans);
    expect(b.verses[0].footnotes).toEqual(['Dikany: « tsilovy » : jereo']);
  });
});
