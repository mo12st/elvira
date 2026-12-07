"""Builds a small valid PDF that carries an XMP metadata packet, for the reader tests."""

xmp = """<?xpacket begin="\ufeff" id="W5M0MpCehiHzreSzNTczkc9d"?>
<x:xmpmeta xmlns:x="adobe:ns:meta/">
 <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
  <rdf:Description rdf:about="" xmlns:dc="http://purl.org/dc/elements/1.1/">
   <dc:title><rdf:Alt><rdf:li xml:lang="x-default">The Long Shelf</rdf:li></rdf:Alt></dc:title>
   <dc:creator><rdf:Seq><rdf:li>Naguib Mahfouz</rdf:li></rdf:Seq></dc:creator>
   <dc:description><rdf:Alt><rdf:li xml:lang="x-default">A novel about a street and the people on it.</rdf:li></rdf:Alt></dc:description>
   <dc:publisher><rdf:Bag><rdf:li>Dar El Shorouk</rdf:li></rdf:Bag></dc:publisher>
   <dc:date><rdf:Seq><rdf:li>1967-01-01</rdf:li></rdf:Seq></dc:date>
   <dc:language><rdf:Bag><rdf:li>ar</rdf:li></rdf:Bag></dc:language>
   <dc:identifier><rdf:Bag><rdf:li>9789770906084</rdf:li></rdf:Bag></dc:identifier>
  </rdf:Description>
 </rdf:RDF>
</x:xmpmeta>
<?xpacket end="w"?>""".encode("utf-8")

objs = {}
objs[1] = b"<< /Type /Catalog /Pages 2 0 R >>"
objs[2] = b"<< /Type /Pages /Kids [3 0 R] /Count 1 >>"
objs[3] = b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 5 0 R >> >> /Contents 4 0 R >>"
content = b"BT /F1 18 Tf 72 760 Td (XMP metadata test) Tj ET"
objs[4] = b"<< /Length " + str(len(content)).encode() + b" >>\nstream\n" + content + b"\nendstream"
objs[5] = b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>"
objs[6] = b"<< /Type /Metadata /Subtype /XML /Length " + str(len(xmp)).encode() + b" >>\nstream\n" + xmp + b"\nendstream"
objs[7] = b"<< /Title () /Author () /Producer (Paper and Ink test) >>"

out = bytearray(b"%PDF-1.4\n")
offsets = {}
for num in sorted(objs):
    offsets[num] = len(out)
    out += f"{num} 0 obj\n".encode() + objs[num] + b"\nendobj\n"
xref = len(out)
count = len(objs) + 1
out += f"xref\n0 {count}\n".encode() + b"0000000000 65535 f \n"
for num in sorted(objs):
    out += f"{offsets[num]:010d} 00000 n \n".encode()
out += f"trailer\n<< /Size {count} /Root 1 0 R /Info 7 0 R >>\nstartxref\n{xref}\n%%EOF\n".encode()

target = "core/data/src/test/resources/with-xmp.pdf"
open(target, "wb").write(bytes(out))
print("wrote", target, len(out), "bytes")
