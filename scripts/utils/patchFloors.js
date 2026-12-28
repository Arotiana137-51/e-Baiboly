// The oldest bundled DB a patch built today still fits, per target: the last
// version with a change no patch can carry (a new table, new or renumbered
// hymns). Raise it with such a change. build:patch lifts index.json's
// minBaseline to it when it writes the next patch, not before, so devices on
// older APKs keep the patches already published for them.

module.exports = {
  // Dictionary table (and the concordance's 20261016).
  bible: 20261021,
  // Meaning notes ([*Dikany: ...]) at the end of stanzas: apps older than the
  // code that shows them would print them raw, so they come with the APK.
  hymns: 20261229,
};
