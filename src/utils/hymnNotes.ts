// Meaning notes in a hymn: `[*...]` blocks written at the end of a stanza.
// The reader shows them under the stanza; everywhere else (marks, search,
// share, notes) the stanza goes without them. Only the note and the spaces
// before it are taken out, so the text left is the stanza as it was and a
// note never moves a saved highlight.
const NOTE = /[ \t]*\[\*([^\]]+)\]/g;

export const splitHymnNotes = (text: string): {text: string; notes: string[]} => {
  if (!text || !text.includes('[*')) {
    return {text, notes: []};
  }
  const notes: string[] = [];
  const stripped = text.replace(NOTE, (_match, body: string) => {
    const note = body.trim();
    if (note) {
      notes.push(note);
    }
    return '';
  });
  return {text: stripped, notes};
};
