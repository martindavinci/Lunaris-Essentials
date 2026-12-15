// SPDX-License-Identifier: GPL-3.0-or-later
// What Lunaris Read Aloud tells about a PDF before reading it: the pages that are pictures of text, which the voice
// cannot read, and whether the text is set in two columns, whose reading order pdf-layout.js does not follow.

// Fewer letters than this on a page that paints a picture: the page is the picture.
const MIN_LETTERS = 20;
// A run kept to one half of the page leaves this share of its width free around the middle.
const GUTTER = 0.02;
// On a two-column page each half holds at least this share of the letters, and lines across the middle almost none.
const MIN_SIDE_SHARE = 0.3;
const MAX_ACROSS_SHARE = 0.1;
// A document is in two columns when this share of its pages with text are.
const MIN_PAGE_SHARE = 0.3;
const LETTERS = /\p{L}/gu;

const letters = (text) => (text.match(LETTERS) ?? []).length;

/** @param {import('./pdf-layout.js').Page[]} pages @returns {number[]} From 0. */
export function pagesWithoutText(pages) {
  return pages.flatMap(({ runs, images }, index) => {
    const count = runs.reduce((sum, { text }) => sum + letters(text), 0);
    return images.length > 0 && count < MIN_LETTERS ? [index] : [];
  });
}

function isTwoColumnPage({ width, runs }) {
  const middle = width / 2;
  const gutter = width * GUTTER;
  let left = 0;
  let right = 0;
  let across = 0;
  for (const { text, x, width: runWidth } of runs) {
    const count = letters(text);
    if (x + runWidth <= middle + gutter) left += count;
    else if (x >= middle - gutter) right += count;
    else across += count;
  }
  const total = left + right + across;
  return total >= MIN_LETTERS && left / total >= MIN_SIDE_SHARE && right / total >= MIN_SIDE_SHARE
    && across / total <= MAX_ACROSS_SHARE;
}

/** @param {import('./pdf-layout.js').Page[]} pages */
export function twoColumns(pages) {
  const withText = pages.filter(({ runs }) => runs.reduce((sum, { text }) => sum + letters(text), 0) >= MIN_LETTERS);
  if (withText.length === 0) return false;
  return withText.filter(isTwoColumnPage).length / withText.length >= MIN_PAGE_SHARE;
}
