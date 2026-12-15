// SPDX-License-Identifier: GPL-3.0-or-later
import test from 'node:test';
import assert from 'node:assert/strict';
import { pagesWithoutText, twoColumns } from '../../app/src/main/assets/ingest/pdf/pdf-checks.js';
import { reflow } from '../../app/src/main/assets/ingest/pdf/pdf-layout.js';

const WIDTH = 612;
const HEIGHT = 792;
const BODY = 12;
const CHAR = 0.5;
const words = 'Il faro era spento da anni e nessuno lo ricordava più nel paese vicino al porto';

const run = (text, x, y) => ({ text, x, y, width: text.length * BODY * CHAR, size: BODY, bold: false });
const page = (runs, images = []) => ({ width: WIDTH, height: HEIGHT, runs, images });
const oneColumn = () => page(Array.from({ length: 30 }, (_, i) => run(words, 72, 100 + i * 16)));
const twoColumnPage = () => page(Array.from({ length: 30 }, (_, i) => [
  run(words.slice(0, 40), 54, 100 + i * 16),
  run(words.slice(40), 330, 100 + i * 16),
]).flat());
const picturePage = () => page([], [{ x: 0, y: 0, width: WIDTH, height: HEIGHT }]);

test('a page with a picture and no text is listed, from 0', () => {
  assert.deepEqual(pagesWithoutText([oneColumn(), picturePage(), oneColumn()]), [1]);
});

test('a blank page is not listed: there is nothing to miss', () => {
  assert.deepEqual(pagesWithoutText([oneColumn(), page([]), oneColumn()]), []);
});

test('lines across the page are one column', () => {
  assert.equal(twoColumns([oneColumn(), oneColumn(), oneColumn()]), false);
});

test('lines kept to each half of the page are two columns', () => {
  assert.equal(twoColumns([twoColumnPage(), twoColumnPage(), oneColumn()]), true);
});

test('one two-column page in many is not a two-column document', () => {
  assert.equal(twoColumns([twoColumnPage(), ...Array.from({ length: 9 }, oneColumn)]), false);
});

test('every block keeps the page it starts on', () => {
  const second = oneColumn();
  second.runs.unshift({ ...run('Il ritorno', 72, 70), size: 20, width: 100 });
  const blocks = reflow([oneColumn(), second], []).flatMap((chapter) => chapter.blocks);
  assert.equal(blocks[0].page, 0);
  assert.deepEqual(blocks.find(({ text }) => text === 'Il ritorno'), { kind: 'heading', level: 2, text: 'Il ritorno', page: 1 });
});
