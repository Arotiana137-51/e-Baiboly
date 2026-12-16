import fs from 'fs';
import os from 'os';
import path from 'path';
const {hashSources} = require('../scripts/utils/autoVersion');

// A Windows checkout gets the YAML sources with CRLF: same text, other bytes.
// The content hash must not see a change there, or every local build stamps a
// new DB version for nothing.
describe('hashSources', () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'hash-'));
  const write = (sub: string, text: string) => {
    fs.mkdirSync(path.join(dir, sub), {recursive: true});
    const p = path.join(dir, sub, 'bible_verse.yaml');
    fs.writeFileSync(p, text, 'utf8');
    return p;
  };

  it('ignores CRLF against LF, and still sees a real change', () => {
    const lf = hashSources([write('lf', "a:\n  verse_text: 'Ary'\n")]);
    expect(hashSources([write('crlf', "a:\r\n  verse_text: 'Ary'\r\n")])).toBe(lf);
    expect(hashSources([write('edit', "a:\n  verse_text: 'Any'\n")])).not.toBe(lf);
  });
});
