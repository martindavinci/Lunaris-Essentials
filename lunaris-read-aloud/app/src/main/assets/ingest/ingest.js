// SPDX-License-Identifier: GPL-3.0-or-later
// Reads one document of a book for Lunaris Read Aloud: the app asks with ingest.extract(), the answer goes
// back through LunarisIngest.part() in pieces. The book's documents are parsed, never shown: a document made
// by DOMParser runs no script and loads nothing.
import { extractBlocks } from './speech/extract.js';

const XHTML = 'http://www.w3.org/1999/xhtml';
const XML_NS = 'http://www.w3.org/XML/1998/namespace';
const PART_SIZE = 256 * 1024;
const HEAD_SIZE = 512;
const LETTER = /\p{L}/u;
const DECLARED_ENCODING = /<\?xml[^>]*encoding=["']([\w.:-]+)["']|<meta[^>]*charset=["']?([\w.:-]+)/i;

function decode(buffer) {
  const head = new TextDecoder('latin1').decode(buffer.slice(0, HEAD_SIZE));
  const match = DECLARED_ENCODING.exec(head);
  try {
    return new TextDecoder(match?.[1] ?? match?.[2] ?? 'utf-8').decode(buffer);
  } catch {
    return new TextDecoder('utf-8').decode(buffer);
  }
}

/** XHTML first; a file the XML parser refuses, or that is not XHTML, is read again as HTML. */
function parse(text, type) {
  const parser = new DOMParser();
  if (type !== 'text/html') {
    const doc = parser.parseFromString(text, 'application/xhtml+xml');
    const refused = doc.getElementsByTagName('parsererror').length > 0 || doc.documentElement?.namespaceURI !== XHTML;
    if (!refused) return { doc, fellBack: false };
  }
  return { doc: parser.parseFromString(text, 'text/html'), fellBack: type !== 'text/html' };
}

/** Nothing of the book stays able to run: scripts and on… handlers go. */
function disarm(doc) {
  for (const script of [...doc.getElementsByTagName('script')]) script.remove();
  for (const el of doc.getElementsByTagName('*')) {
    for (const { name } of [...el.attributes]) {
      if (name.toLowerCase().startsWith('on')) el.removeAttribute(name);
    }
  }
}

function langOf(doc, fallback) {
  const root = doc.documentElement;
  return root?.getAttributeNS(XML_NS, 'lang') || root?.getAttribute('xml:lang') || root?.getAttribute('lang')
    || doc.body?.getAttribute('lang') || fallback || '';
}

/** Pieces of at most PART_SIZE units that never split a surrogate pair. */
function pieces(text) {
  const out = [];
  for (let start = 0; start < text.length;) {
    let end = Math.min(start + PART_SIZE, text.length);
    const code = text.charCodeAt(end - 1);
    if (end < text.length && code >= 0xd800 && code <= 0xdbff) end -= 1;
    out.push(text.slice(start, end));
    start = end;
  }
  return out.length ? out : [''];
}

async function extract(id, url, type, lang) {
  try {
    const response = await fetch(url);
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    const { doc, fellBack } = parse(decode(await response.arrayBuffer()), type);
    disarm(doc);
    const root = doc.body ?? doc.documentElement;
    const docLang = langOf(doc, lang);
    const blocks = root ? extractBlocks(root, { sourceMode: 'skip', lang: docLang }) : [];
    const answer = JSON.stringify({
      lang: docLang,
      letters: LETTER.test(root?.textContent ?? ''),
      fellBack,
      blocks: blocks.map(({ kind, level, sentences }) => ({ kind, level: level ?? 0, text: sentences.map((s) => s.text).join(' ') })),
    });
    const parts = pieces(answer);
    parts.forEach((part, i) => LunarisIngest.part(id, i, parts.length, part));
  } catch (error) {
    LunarisIngest.failed(id, String(error));
  }
}

window.ingest = { extract };
LunarisIngest.ready();
