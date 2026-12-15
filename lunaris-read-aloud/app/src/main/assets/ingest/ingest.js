// SPDX-License-Identifier: GPL-3.0-or-later
// Reads for Lunaris Read Aloud: one document of a book with ingest.extract(), a whole PDF with ingest.pdf(). The
// answer goes back through LunarisIngest.part() in pieces. The book's documents are parsed, never shown: a document
// made by DOMParser runs no script and loads nothing.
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

function send(id, answer) {
  const parts = pieces(JSON.stringify(answer));
  parts.forEach((part, i) => LunarisIngest.part(id, i, parts.length, part));
}

const SET_ASIDE = 'pre, math';
const MARK = /^\u27e6lunaris-(\d+)\u27e7$/;

/**
 * Code and formulas stay on screen, and the voice says a short word for them; the extractor would drop
 * them. Each one in its own block is put aside before it runs and left as a paragraph holding a marker,
 * which comes back as a code or formula block. A formula inside a sentence stays out, as before.
 */
function setAside(root, doc) {
  const aside = [];
  for (const el of [...root.querySelectorAll(SET_ASIDE)]) {
    if (el.parentElement?.closest(SET_ASIDE)) continue;
    const formula = el.localName === 'math';
    const text = (formula ? el.getAttribute('alttext') || el.textContent : el.textContent).replace(/\s+$/, '');
    const parent = el.parentElement;
    const alone = parent && parent !== root && parent.textContent.trim() === el.textContent.trim();
    if (formula && !alone && el.getAttribute('display') !== 'block') continue;
    if (!text.trim()) continue;
    const marker = doc.createElement('p');
    marker.textContent = `\u27e6lunaris-${aside.length}\u27e7`;
    (formula && alone ? parent : el).replaceWith(marker);
    aside.push({ kind: formula ? 'formula' : 'code', text: formula ? text.replace(/\s+/g, '') : text });
  }
  return aside;
}

function putBack(block, aside) {
  const index = block.text.match(MARK)?.[1];
  return index === undefined ? block : { kind: aside[index].kind, level: 0, text: aside[index].text };
}

async function extract(id, url, type, lang) {
  try {
    const response = await fetch(url);
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    const { doc, fellBack } = parse(decode(await response.arrayBuffer()), type);
    disarm(doc);
    const root = doc.body ?? doc.documentElement;
    const docLang = langOf(doc, lang);
    const letters = LETTER.test(root?.textContent ?? '');
    const aside = root ? setAside(root, doc) : [];
    const blocks = root ? extractBlocks(root, { sourceMode: 'skip', lang: docLang }) : [];
    send(id, {
      lang: docLang,
      letters,
      fellBack,
      blocks: blocks
        .map(({ kind, level, sentences }) => ({ kind, level: level ?? 0, text: sentences.map((s) => s.text).join(' ') }))
        .map((block) => putBack(block, aside)),
    });
  } catch (error) {
    LunarisIngest.failed(id, String(error));
  }
}

/** A figure is read by its caption, if it has one; the rest of a PDF's blocks as they are. */
function readable(block) {
  if (block.kind !== 'figure') return block;
  return block.caption ? { kind: 'paragraph', text: block.caption, page: block.page } : null;
}

async function pdf(id, url, password) {
  try {
    const [pdfjs, { PdfError, readPdf, releasePdf }, { reflow }, { pagesWithoutText, twoColumns }] = await Promise.all([
      import('./pdfjs/pdf.min.mjs'), import('./pdf/pdf-source.js'), import('./pdf/pdf-layout.js'), import('./pdf/pdf-checks.js'),
    ]);
    pdfjs.GlobalWorkerOptions.workerSrc = new URL('./pdfjs/pdf.worker.min.mjs', import.meta.url).href;
    const response = await fetch(url);
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    const data = new Uint8Array(await response.arrayBuffer());
    let read;
    try {
      read = await readPdf(data, pdfjs, {
        password: password || undefined,
        disableFontFace: true,
        cMapUrl: new URL('./pdfjs/cmaps/', import.meta.url).href,
        cMapPacked: true,
        standardFontDataUrl: new URL('./pdfjs/standard_fonts/', import.meta.url).href,
      });
    } catch (error) {
      if (!(error instanceof PdfError)) throw error;
      send(id, { error: error.code === 'password' && password ? 'wrong-password' : error.code });
      return;
    }
    const { info, pages, marks } = read;
    const chapters = reflow(pages, marks).map(({ title, blocks }) => ({ title, blocks: blocks.map(readable).filter(Boolean) }));
    await releasePdf(read.pdf);
    send(id, { title: info.title, lang: info.language, columns: twoColumns(pages), emptyPages: pagesWithoutText(pages), chapters });
  } catch (error) {
    LunarisIngest.failed(id, String(error));
  }
}

window.ingest = { extract, pdf };
LunarisIngest.ready();
