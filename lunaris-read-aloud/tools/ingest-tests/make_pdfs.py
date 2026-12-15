"""Writes the PDFs of the device tests (app/src/androidTest/assets/pdf/). Usage: python make_pdfs.py <folder>

Plain PDF 1.4 with Helvetica, written by hand so every line sits where the test needs it. The locked copy is
made with pypdf (RC4-128, password Lunaris-2026)."""
import sys
import zlib
from pathlib import Path

W, H = 612, 792
BODY = 12
WORDS = ("Il faro era spento da anni e nessuno nel paese lo ricordava piu. Marta sali le scale "
         "una per una contando i gradini, come faceva da bambina con il nonno. ").split()


def lines(width_chars, count, seed=0):
    words = WORDS[seed % len(WORDS):] + WORDS * 20
    out, line = [], ""
    for word in words:
        if len(line) + len(word) + 1 > width_chars:
            out.append(line)
            line = word
            if len(out) == count:
                break
        else:
            line = f"{line} {word}".strip()
    return out


def esc(text):
    return text.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")


def page_stream(texts, image):
    ops = []
    if image:
        ops.append(f"q {W} 0 0 {H} 0 0 cm /Im1 Do Q")
    for x, y, size, text in texts:
        ops.append(f"BT /F1 {size} Tf {x} {H - y} Td ({esc(text)}) Tj ET")
    return "\n".join(ops).encode("latin-1")


def write(path, pages, title):
    objects = []
    def add(body):
        objects.append(body)
        return len(objects)
    catalog = add(None)
    pages_id = add(None)
    font = add(b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>")
    pixel = zlib.compress(bytes([128]))
    image = add(b"<< /Type /XObject /Subtype /Image /Width 1 /Height 1 /ColorSpace /DeviceGray /BitsPerComponent 8 "
                b"/Filter /FlateDecode /Length " + str(len(pixel)).encode() + b" >>\nstream\n" + pixel + b"\nendstream")
    kids = []
    for texts, has_image in pages:
        data = page_stream(texts, has_image)
        content = add(b"<< /Length " + str(len(data)).encode() + b" >>\nstream\n" + data + b"\nendstream")
        kids.append(add(f"<< /Type /Page /Parent {pages_id} 0 R /MediaBox [0 0 {W} {H}] /Contents {content} 0 R "
                        f"/Resources << /Font << /F1 {font} 0 R >> /XObject << /Im1 {image} 0 R >> >> >>".encode()))
    objects[catalog - 1] = f"<< /Type /Catalog /Pages {pages_id} 0 R >>".encode()
    objects[pages_id - 1] = f"<< /Type /Pages /Kids [{' '.join(f'{k} 0 R' for k in kids)}] /Count {len(kids)} >>".encode()
    info = add(f"<< /Title ({esc(title)}) >>".encode())
    out = bytearray(b"%PDF-1.4\n")
    offsets = []
    for number, body in enumerate(objects, 1):
        offsets.append(len(out))
        out += f"{number} 0 obj\n".encode() + body + b"\nendobj\n"
    xref = len(out)
    out += f"xref\n0 {len(objects) + 1}\n0000000000 65535 f \n".encode()
    out += b"".join(f"{o:010d} 00000 n \n".encode() for o in offsets)
    out += f"trailer\n<< /Size {len(objects) + 1} /Root {catalog} 0 R /Info {info} 0 R >>\nstartxref\n{xref}\n%%EOF\n".encode()
    Path(path).write_bytes(out)


def text_page(number, seed, head=True):
    texts = [(72, 40, 9, "IL REGISTRO DEL FARO")] if head else []
    texts += [(72, 100 + i * 16, BODY, line) for i, line in enumerate(lines(80, 30, seed))]
    texts.append((W / 2, 760, 9, str(number)))
    return texts, False


def columns_page(seed):
    left = [(54, 100 + i * 16, BODY, line) for i, line in enumerate(lines(38, 30, seed))]
    right = [(330, 100 + i * 16, BODY, line) for i, line in enumerate(lines(38, 30, seed + 7))]
    return left + right, False


def main(folder):
    folder = Path(folder)
    folder.mkdir(parents=True, exist_ok=True)
    write(folder / "book.pdf", [text_page(1, 0), text_page(2, 3), ([], True), text_page(4, 5)], "Il registro del faro")
    write(folder / "scan.pdf", [([], True), ([], True)], "Scansione")
    write(folder / "columns.pdf", [columns_page(0), columns_page(2), columns_page(4)], "Due colonne")
    from pypdf import PdfReader, PdfWriter
    writer = PdfWriter(clone_from=PdfReader(folder / "book.pdf"))
    writer.encrypt("Lunaris-2026", algorithm="RC4-128")
    with open(folder / "locked.pdf", "wb") as out:
        writer.write(out)


main(sys.argv[1])
