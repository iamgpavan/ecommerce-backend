#!/usr/bin/env python3
"""Builds the project report: report.md (simple markup) -> Flat ODT -> PDF and DOCX via LibreOffice.

Two passes: the first PDF is read with pdftotext to find the page of every heading, table and
figure, and the second pass writes those page numbers into the contents and the lists.

Usage: python3 docs/report/build.py      (needs soffice and pdftotext on the PATH)
"""
import base64
import json
import re
import subprocess
import sys
from pathlib import Path
from xml.sax.saxutils import escape

HERE = Path(__file__).resolve().parent
IMAGES = HERE.parent / "images"
OUT = HERE / "out"
NAME = "Project-Report"

A4_W, A4_H = 8.27, 11.69
MARGIN_LR, MARGIN_TB = 1.25, 1.0
TEXT_W = A4_W - 2 * MARGIN_LR          # portrait text width (inches)
LAND_TEXT_W = A4_H - 2 * MARGIN_LR
LAND_TEXT_H = A4_W - 2 * MARGIN_TB - 0.9

NS = ('xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0" '
      'xmlns:style="urn:oasis:names:tc:opendocument:xmlns:style:1.0" '
      'xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0" '
      'xmlns:table="urn:oasis:names:tc:opendocument:xmlns:table:1.0" '
      'xmlns:draw="urn:oasis:names:tc:opendocument:xmlns:drawing:1.0" '
      'xmlns:fo="urn:oasis:names:tc:opendocument:xmlns:xsl-fo-compatible:1.0" '
      'xmlns:xlink="http://www.w3.org/1999/xlink" '
      'xmlns:svg="urn:oasis:names:tc:opendocument:xmlns:svg-compatible:1.0" '
      'xmlns:loext="urn:org:documentfoundation:names:experimental:office:xmlns:loext:1.0"')

FONT = "Times New Roman"
MONO = "Courier New"


def styles():
    body = (f'<style:text-properties style:font-name="{FONT}" fo:font-size="12pt" fo:color="#000000" '
            f'fo:language="en" fo:country="GB"/>')
    return f"""
<office:font-face-decls>
 <style:font-face style:name="{FONT}" svg:font-family="'{FONT}'" style:font-family-generic="roman"/>
 <style:font-face style:name="{MONO}" svg:font-family="'{MONO}'" style:font-family-generic="modern" style:font-pitch="fixed"/>
</office:font-face-decls>
<office:styles>
 <style:default-style style:family="paragraph">
  <style:paragraph-properties fo:orphans="2" fo:widows="2"/>{body}
 </style:default-style>
 <style:style style:name="Standard" style:family="paragraph">{body}</style:style>
 <style:style style:name="Body" style:family="paragraph" style:parent-style-name="Standard">
  <style:paragraph-properties fo:text-align="justify" fo:line-height="150%" fo:margin-top="0in" fo:margin-bottom="0.1in"/>
 </style:style>
 <style:style style:name="Center" style:family="paragraph" style:parent-style-name="Standard">
  <style:paragraph-properties fo:text-align="center" fo:line-height="150%" fo:margin-bottom="0.1in"/>
 </style:style>
 <style:style style:name="TitleBig" style:family="paragraph" style:parent-style-name="Center">
  <style:text-properties fo:font-size="20pt" fo:font-weight="bold"/>
 </style:style>
 <style:style style:name="TitleMid" style:family="paragraph" style:parent-style-name="Center">
  <style:text-properties fo:font-size="16pt" fo:font-weight="bold"/>
 </style:style>
 <style:style style:name="H1" style:family="paragraph" style:parent-style-name="Standard" style:default-outline-level="1" style:master-page-name="Standard">
  <style:paragraph-properties fo:text-align="center" fo:break-before="page" fo:margin-top="0in" fo:margin-bottom="0.25in" fo:keep-with-next="always"/>
  <style:text-properties fo:font-size="14pt" fo:font-weight="bold"/>
 </style:style>
 <style:style style:name="H2" style:family="paragraph" style:parent-style-name="Standard" style:default-outline-level="2">
  <style:paragraph-properties fo:text-align="start" fo:margin-top="0.18in" fo:margin-bottom="0.1in" fo:keep-with-next="always"/>
  <style:text-properties fo:font-size="14pt" fo:font-weight="bold"/>
 </style:style>
 <style:style style:name="H3" style:family="paragraph" style:parent-style-name="Standard" style:default-outline-level="3">
  <style:paragraph-properties fo:text-align="start" fo:margin-top="0.12in" fo:margin-bottom="0.06in" fo:keep-with-next="always"/>
  <style:text-properties fo:font-size="12pt" fo:font-weight="bold"/>
 </style:style>
 <style:style style:name="ListPara" style:family="paragraph" style:parent-style-name="Standard">
  <style:paragraph-properties fo:text-align="start" fo:line-height="100%" fo:margin-bottom="0.05in"/>
 </style:style>
 <style:style style:name="Code" style:family="paragraph" style:parent-style-name="Standard">
  <style:paragraph-properties fo:text-align="start" fo:line-height="100%" fo:margin="0in" fo:background-color="#f4f4f4" fo:padding-left="0.08in"/>
  <style:text-properties style:font-name="{MONO}" fo:font-size="8.5pt"/>
 </style:style>
 <style:style style:name="CodeEnd" style:family="paragraph" style:parent-style-name="Code">
  <style:paragraph-properties fo:margin-bottom="0.14in"/>
 </style:style>
 <style:style style:name="Figure" style:family="paragraph" style:parent-style-name="Standard">
  <style:paragraph-properties fo:text-align="center" fo:margin-top="0.1in" fo:margin-bottom="0.04in" fo:keep-with-next="always"/>
 </style:style>
 <style:style style:name="FigCaption" style:family="paragraph" style:parent-style-name="Standard">
  <style:paragraph-properties fo:text-align="center" fo:margin-bottom="0.18in"/>
  <style:text-properties fo:font-size="11pt" fo:font-weight="bold"/>
 </style:style>
 <style:style style:name="TabCaption" style:family="paragraph" style:parent-style-name="FigCaption">
  <style:paragraph-properties fo:margin-top="0.12in" fo:margin-bottom="0.06in" fo:keep-with-next="always"/>
 </style:style>
 <style:style style:name="Cell" style:family="paragraph" style:parent-style-name="Standard">
  <style:paragraph-properties fo:text-align="start" fo:line-height="100%"/>
  <style:text-properties fo:font-size="10.5pt"/>
 </style:style>
 <style:style style:name="CellHead" style:family="paragraph" style:parent-style-name="Cell">
  <style:text-properties fo:font-weight="bold"/>
 </style:style>
 <style:style style:name="Toc1" style:family="paragraph" style:parent-style-name="Standard">
  <style:paragraph-properties fo:line-height="150%">
   <style:tab-stops><style:tab-stop style:position="{TEXT_W:.2f}in" style:type="right" style:leader-style="dotted" style:leader-text="."/></style:tab-stops>
  </style:paragraph-properties>
  <style:text-properties fo:font-weight="bold"/>
 </style:style>
 <style:style style:name="Toc2" style:family="paragraph" style:parent-style-name="Toc1">
  <style:paragraph-properties fo:margin-left="0.3in"/>
  <style:text-properties fo:font-weight="normal"/>
 </style:style>
 <style:style style:name="Footer" style:family="paragraph" style:parent-style-name="Standard">
  <style:paragraph-properties fo:text-align="center"/>
  <style:text-properties fo:font-size="10pt"/>
 </style:style>
 <style:style style:name="Bold" style:family="text"><style:text-properties fo:font-weight="bold"/></style:style>
 <style:style style:name="Italic" style:family="text"><style:text-properties fo:font-style="italic"/></style:style>
 <style:style style:name="Mono" style:family="text"><style:text-properties style:font-name="{MONO}" fo:font-size="10.5pt"/></style:style>
 <style:style style:name="Placeholder" style:family="text"><style:text-properties fo:background-color="#fff59d"/></style:style>
 <text:list-style style:name="LBullet">
  <text:list-level-style-bullet text:level="1" text:bullet-char="•">
   <style:list-level-properties text:list-level-position-and-space-mode="label-alignment">
    <style:list-level-label-alignment text:label-followed-by="listtab" text:list-tab-stop-position="0.3in" fo:text-indent="-0.2in" fo:margin-left="0.3in"/>
   </style:list-level-properties>
  </text:list-level-style-bullet>
  <text:list-level-style-bullet text:level="2" text:bullet-char="◦">
   <style:list-level-properties text:list-level-position-and-space-mode="label-alignment">
    <style:list-level-label-alignment text:label-followed-by="listtab" text:list-tab-stop-position="0.6in" fo:text-indent="-0.2in" fo:margin-left="0.6in"/>
   </style:list-level-properties>
  </text:list-level-style-bullet>
 </text:list-style>
 <text:list-style style:name="LNum">
  <text:list-level-style-number text:level="1" style:num-suffix="." style:num-format="1">
   <style:list-level-properties text:list-level-position-and-space-mode="label-alignment">
    <style:list-level-label-alignment text:label-followed-by="listtab" text:list-tab-stop-position="0.3in" fo:text-indent="-0.25in" fo:margin-left="0.3in"/>
   </style:list-level-properties>
  </text:list-level-style-number>
 </text:list-style>
</office:styles>
<office:automatic-styles>
 <style:page-layout style:name="PLPortrait">
  <style:page-layout-properties fo:page-width="{A4_W}in" fo:page-height="{A4_H}in" style:print-orientation="portrait"
     fo:margin-left="{MARGIN_LR}in" fo:margin-right="{MARGIN_LR}in" fo:margin-top="{MARGIN_TB}in" fo:margin-bottom="0.6in"/>
  <style:footer-style><style:header-footer-properties fo:min-height="0.4in" fo:margin-top="0.15in"/></style:footer-style>
 </style:page-layout>
 <style:page-layout style:name="PLTitle">
  <style:page-layout-properties fo:page-width="{A4_W}in" fo:page-height="{A4_H}in" style:print-orientation="portrait"
     fo:margin-left="{MARGIN_LR}in" fo:margin-right="{MARGIN_LR}in" fo:margin-top="{MARGIN_TB}in" fo:margin-bottom="{MARGIN_TB}in"/>
 </style:page-layout>
 <style:page-layout style:name="PLLandscape">
  <style:page-layout-properties fo:page-width="{A4_H}in" fo:page-height="{A4_W}in" style:print-orientation="landscape"
     fo:margin-left="{MARGIN_LR}in" fo:margin-right="{MARGIN_LR}in" fo:margin-top="{MARGIN_TB}in" fo:margin-bottom="0.6in"/>
  <style:footer-style><style:header-footer-properties fo:min-height="0.4in" fo:margin-top="0.15in"/></style:footer-style>
 </style:page-layout>
 <style:style style:name="TitleFirst" style:family="paragraph" style:parent-style-name="TitleBig" style:master-page-name="First">
  <style:paragraph-properties fo:margin-top="0.6in"/>
 </style:style>
 <style:style style:name="PLand" style:family="paragraph" style:parent-style-name="Figure" style:master-page-name="Landscape">
  <style:paragraph-properties fo:break-before="page"/>
 </style:style>
 <style:style style:name="BodyPortrait" style:family="paragraph" style:parent-style-name="Body" style:master-page-name="Standard">
  <style:paragraph-properties fo:break-before="page"/>
 </style:style>
 <style:style style:name="H2Portrait" style:family="paragraph" style:parent-style-name="H2" style:master-page-name="Standard">
  <style:paragraph-properties fo:break-before="page" fo:margin-top="0in"/>
 </style:style>
 <style:style style:name="CenterBreak" style:family="paragraph" style:parent-style-name="Center" style:master-page-name="Standard">
  <style:paragraph-properties fo:break-before="page"/>
 </style:style>
 <style:style style:name="fr" style:family="graphic">
  <style:graphic-properties style:vertical-pos="top" style:vertical-rel="baseline" fo:border="none" style:wrap="none"/>
 </style:style>
 <style:style style:name="Tbl" style:family="table">
  <style:table-properties style:width="{TEXT_W:.2f}in" table:align="center" fo:margin-bottom="0.15in"/>
 </style:style>
 <style:style style:name="TdHead" style:family="table-cell">
  <style:table-cell-properties fo:background-color="#e7e7e7" fo:padding="0.04in" fo:border="0.5pt solid #000000"/>
 </style:style>
 <style:style style:name="Td" style:family="table-cell">
  <style:table-cell-properties fo:padding="0.04in" fo:border="0.5pt solid #000000"/>
 </style:style>
 {{COLSTYLES}}
</office:automatic-styles>
<office:master-styles>
 <style:master-page style:name="First" style:page-layout-name="PLTitle" style:next-style-name="Standard"/>
 <style:master-page style:name="Standard" style:page-layout-name="PLPortrait">
  <style:footer><text:p text:style-name="Footer"><text:page-number text:select-page="current"/></text:p></style:footer>
 </style:master-page>
 <style:master-page style:name="Landscape" style:page-layout-name="PLLandscape">
  <style:footer><text:p text:style-name="Footer"><text:page-number text:select-page="current"/></text:p></style:footer>
 </style:master-page>
</office:master-styles>
"""


# ------------------------------------------------------------------ inline markup
def inline(s):
    out = []
    pos = 0
    for m in re.finditer(r"\*\*(.+?)\*\*|`([^`]+)`|\*(.+?)\*|<<(.+?)>>", s):
        out.append(escape(s[pos:m.start()]))
        if m.group(1) is not None:
            out.append(f'<text:span text:style-name="Bold">{escape(m.group(1))}</text:span>')
        elif m.group(2) is not None:
            out.append(f'<text:span text:style-name="Mono">{escape(m.group(2))}</text:span>')
        elif m.group(3) is not None:
            out.append(f'<text:span text:style-name="Italic">{escape(m.group(3))}</text:span>')
        else:
            out.append(f'<text:span text:style-name="Placeholder">{escape(m.group(4))}</text:span>')
        pos = m.end()
    out.append(escape(s[pos:]))
    return "".join(out).replace("\t", "<text:tab/>")


def code_line(s):
    s = escape(s)
    return re.sub(r" {2,}", lambda m: f' <text:s text:c="{len(m.group(0)) - 1}"/>', s) or ""


def svg_size(path):
    head = path.read_text(encoding="utf-8")[:400]
    w = float(re.search(r'width="([\d.]+)"', head).group(1))
    h = float(re.search(r'height="([\d.]+)"', head).group(1))
    return w, h


# ------------------------------------------------------------------ builder
class Builder:
    def __init__(self, pages):
        self.pages = pages or {}
        self.parts = []
        self.chapter = 0
        self.fig = 0
        self.tab = 0
        self.figures = []      # (number, title)
        self.tables = []
        self.headings = []     # (level, text)
        self.colstyles = []
        self.frames = 0
        self.portrait_next = False

    def p(self, style, text):
        self.parts.append(f'<text:p text:style-name="{style}">{text}</text:p>')

    def take_portrait(self, style):
        if self.portrait_next:
            self.portrait_next = False
            return {"Body": "BodyPortrait", "H2": "H2Portrait", "H1": "H1", "Center": "CenterBreak"}.get(style, style)
        return style

    def heading(self, level, text, numbered=True):
        if level == 1:
            self.portrait_next = False
            if numbered:
                self.chapter += 1
                self.fig = self.tab = 0
                label = f"{self.chapter}. {text}"
            else:
                label = text
            self.headings.append((1, label))
            self.parts.append(f'<text:h text:style-name="H1" text:outline-level="1">{inline(label)}</text:h>')
        else:
            style = self.take_portrait(f"H{level}")
            if level == 2:
                self.headings.append((2, text))
            self.parts.append(f'<text:h text:style-name="{style}" text:outline-level="{level}">{inline(text)}</text:h>')

    def para(self, text, style="Body"):
        self.p(self.take_portrait(style), inline(text))

    def frame(self, path, width_in, height_in):
        self.frames += 1
        data = base64.b64encode(path.read_bytes()).decode()
        mime = "image/svg+xml" if path.suffix == ".svg" else "image/png"
        return (f'<draw:frame draw:style-name="fr" draw:name="img{self.frames}" text:anchor-type="as-char" '
                f'svg:width="{width_in:.3f}in" svg:height="{height_in:.3f}in" draw:z-index="0">'
                f'<draw:image draw:mime-type="{mime}"><office:binary-data>{data}</office:binary-data></draw:image>'
                f'</draw:frame>')

    def figure(self, name, caption, landscape=False, scale=1.0):
        path = IMAGES / f"{name}.svg"
        w, h = svg_size(path)
        if self.portrait_next and not landscape:
            raise SystemExit(f"figure {name}: put a paragraph or heading after a landscape figure")
        self.fig += 1
        num = f"{self.chapter}.{self.fig}"
        self.figures.append((num, caption))
        if landscape:
            width = LAND_TEXT_W
            height = width * h / w
            if height > LAND_TEXT_H:
                height = LAND_TEXT_H
                width = height * w / h
            self.p("PLand", self.frame(path, width, height))
            self.portrait_next = True
        else:
            width = TEXT_W * scale
            height = width * h / w
            if height > 7.6:
                height = 7.6
                width = height * w / h
            self.p("Figure", self.frame(path, width, height))
        self.p("FigCaption", inline(f"Figure {num}: {caption}"))

    def table(self, caption, weights, rows):
        if caption:
            self.tab += 1
            num = f"{self.chapter}.{self.tab}"
            self.tables.append((num, caption))
            self.p(self.take_portrait("TabCaption") if False else "TabCaption", inline(f"Table {num}: {caption}"))
        self.raw_table(rows, weights)

    def raw_table(self, rows, weights, header=True):
        tid = len(self.colstyles)
        total = sum(weights)
        cols = []
        for i, wgt in enumerate(weights):
            name = f"T{tid}C{i}"
            self.colstyles.append(f'<style:style style:name="{name}" style:family="table-column">'
                                  f'<style:table-column-properties style:column-width="{TEXT_W * wgt / total:.3f}in"/>'
                                  f'</style:style>')
            cols.append(f'<table:table-column table:style-name="{name}"/>')
        out = [f'<table:table table:name="Table{tid}" table:style-name="Tbl">', "".join(cols)]

        def row(cells, head):
            cell_style, para = ("TdHead", "CellHead") if head else ("Td", "Cell")
            r = "".join(f'<table:table-cell table:style-name="{cell_style}" office:value-type="string">'
                        + "".join(f'<text:p text:style-name="{para}">{inline(x)}</text:p>' for x in c.split("<br>"))
                        + "</table:table-cell>" for c in cells)
            return f"<table:table-row>{r}</table:table-row>"

        if header:
            out.append(f"<table:table-header-rows>{row(rows[0], True)}</table:table-header-rows>")
            rows = rows[1:]
        out += [row(r, False) for r in rows]
        out.append("</table:table>")
        self.parts.append("".join(out))

    def bullets(self, items, numbered=False):
        style = "LNum" if numbered else "LBullet"
        out = [f'<text:list text:style-name="{style}">']
        i = 0
        while i < len(items):
            level, text = items[i]
            out.append(f'<text:list-item><text:p text:style-name="ListPara">{inline(text)}</text:p>')
            sub = []
            while i + 1 < len(items) and items[i + 1][0] > level:
                i += 1
                sub.append(items[i][1])
            if sub:
                out.append(f'<text:list text:style-name="{style}">' + "".join(
                    f'<text:list-item><text:p text:style-name="ListPara">{inline(s)}</text:p></text:list-item>'
                    for s in sub) + "</text:list>")
            out.append("</text:list-item>")
            i += 1
        out.append("</text:list>")
        self.parts.append("".join(out))

    def code(self, lines):
        for i, ln in enumerate(lines):
            self.p("CodeEnd" if i == len(lines) - 1 else "Code", code_line(ln))

    # -------------------------------------------------------------- generated pages
    def page_of(self, key):
        return str(self.pages.get(key, "")) if self.pages else ""

    def toc(self, headings):
        self.parts.append('<text:h text:style-name="H1" text:outline-level="1">Table of Contents</text:h>')
        for level, text in headings:
            self.p("Toc1" if level == 1 else "Toc2", f"{inline(text)}<text:tab/>{self.page_of('h:' + text)}")

    def list_of(self, kind, items):
        title = "List of Tables" if kind == "t" else "List of Figures"
        self.parts.append(f'<text:h text:style-name="H1" text:outline-level="1">{title}</text:h>')
        rows = [[f"{'Table' if kind == 't' else 'Figure'} No.", "Title", "Page No."]]
        rows += [[n, t, self.page_of(f"{kind}:{n}")] for n, t in items]
        self.raw_table(rows, [1.3, 6, 1.1])

    def document(self):
        body = "".join(self.parts)
        st = styles().replace("{COLSTYLES}", "".join(self.colstyles))
        return (f'<?xml version="1.0" encoding="UTF-8"?>\n<office:document {NS} office:version="1.3" '
                f'office:mimetype="application/vnd.oasis.opendocument.text">{st}'
                f'<office:body><office:text>{body}</office:text></office:body></office:document>')


# ------------------------------------------------------------------ markup parser
def parse(src, b, details, prior):
    lines = src.split("\n")
    i = 0
    para = []

    def flush():
        if para:
            b.para(" ".join(para))
            para.clear()

    while i < len(lines):
        ln = lines[i]
        s = ln.strip()
        if not s or s.startswith("%%"):
            flush()
            i += 1
            continue
        for k, v in details.items():
            s = s.replace("{" + k + "}", v)
        if s.startswith("```"):
            flush()
            j = i + 1
            block = []
            while not lines[j].strip().startswith("```"):
                block.append(lines[j].rstrip())
                j += 1
            b.code(block)
            i = j + 1
            continue
        if s.startswith("@"):
            flush()
            cmd, _, arg = s[1:].partition(" ")
            if cmd == "toc":
                b.toc(prior["headings"])
            elif cmd == "lot":
                b.list_of("t", prior["tables"])
            elif cmd == "lof":
                b.list_of("f", prior["figures"])
            elif cmd in ("fig", "figL"):
                name, _, rest = arg.partition("|")
                scale = 1.0
                cap = rest.strip()
                m = re.match(r"([\d.]+)\s*\|\s*(.*)", cap)
                if m:
                    scale, cap = float(m.group(1)), m.group(2)
                b.figure(name.strip(), cap, landscape=cmd == "figL", scale=scale)
            elif cmd == "pagebreak":
                b.parts.append('<text:p text:style-name="CenterBreak"/>')
            elif cmd == "first":
                b.parts.append(f'<text:p text:style-name="TitleFirst">{inline(arg)}</text:p>')
            elif cmd in ("center", "titlebig", "titlemid"):
                style = {"center": "Center", "titlebig": "TitleBig", "titlemid": "TitleMid"}[cmd]
                b.p(style, inline(arg))
            elif cmd == "space":
                for _ in range(int(arg or 1)):
                    b.p("Center", "")
            elif cmd == "chapter0":
                b.heading(1, arg, numbered=False)
            elif cmd == "table":
                cap, _, wts = arg.rpartition("|")
                weights = [float(x) for x in wts.split(",")]
                rows = []
                j = i + 1
                while j < len(lines) and lines[j].strip().startswith("|"):
                    row = [c.strip() for c in lines[j].strip().strip("|").split(" | ")]
                    rows.append(row)
                    j += 1
                b.table(cap.strip(), weights, rows)
                i = j
                continue
            else:
                raise SystemExit(f"unknown command @{cmd}")
            i += 1
            continue
        m = re.match(r"(#{1,3}) (.*)", s)
        if m:
            flush()
            b.heading(len(m.group(1)), m.group(2))
            i += 1
            continue
        m = re.match(r"^(\s*)([-*]|\d+\.) (.*)", ln)
        if m:
            flush()
            numbered = m.group(2)[0].isdigit()
            items = []
            while i < len(lines):
                m = re.match(r"^(\s*)([-*]|\d+\.) (.*)", lines[i])
                if not m:
                    if lines[i].startswith("    ") and lines[i].strip() and items:
                        items[-1] = (items[-1][0], items[-1][1] + " " + lines[i].strip())
                        i += 1
                        continue
                    break
                items.append((len(m.group(1)) // 2, m.group(3).strip()))
                i += 1
            b.bullets(items, numbered)
            continue
        para.append(s)
        i += 1
    flush()


def build(pages, prior):
    details = json.loads((HERE / "details.json").read_text(encoding="utf-8"))
    details = {k: (f"<<{v}>>" if v.startswith("<") else v) for k, v in details.items()}
    b = Builder(pages)
    parse((HERE / "report.md").read_text(encoding="utf-8"), b, details, prior)
    OUT.mkdir(exist_ok=True)
    fodt = OUT / f"{NAME}.fodt"
    fodt.write_text(b.document(), encoding="utf-8")
    return b, fodt


def convert(fodt, fmt):
    subprocess.run(["soffice", "--headless", "--convert-to", fmt, "--outdir", str(OUT), str(fodt)],
                   check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def find_pages(b, pdf):
    text = subprocess.run(["pdftotext", "-layout", str(pdf), "-"], check=True, capture_output=True,
                          text=True).stdout
    pages = text.split("\f")
    norm = [re.sub(r"\s+", " ", p) for p in pages]
    start = next(i for i, p in enumerate(norm) if "List of Figures" in p and "Figure No." in p) + 1
    found = {}

    def locate(key, needle):
        needle = re.sub(r"\s+", " ", needle)
        for i in range(start, len(norm)):
            if needle in norm[i]:
                found[key] = i + 1
                return
        if not key.startswith(("h:Certification", "h:Declaration", "h:Acknowledgment")):
            print(f"  page not found for {key!r}", file=sys.stderr)

    for level, text in b.headings:
        if text in ("Table of Contents", "List of Tables", "List of Figures"):
            continue
        locate("h:" + text, re.sub(r"\*\*|`", "", text))
    for n, _ in b.tables:
        locate(f"t:{n}", f"Table {n}:")
    for n, _ in b.figures:
        locate(f"f:{n}", f"Figure {n}:")
    return found, len(pages) - (1 if not pages[-1].strip() else 0)


def main():
    prior = {"headings": [], "tables": [], "figures": []}
    b, fodt = build({}, prior)       # pass 1: discover headings, tables, figures
    prior = {"headings": [h for h in b.headings
                          if h[1] not in ("Table of Contents", "List of Tables", "List of Figures",
                                                       "Certification", "Declaration", "Acknowledgment")],
             "tables": b.tables, "figures": b.figures}
    b, fodt = build({}, prior)       # pass 2: same layout, empty page numbers
    convert(fodt, "pdf")
    pages, total = find_pages(b, OUT / f"{NAME}.pdf")
    b, fodt = build(pages, prior)    # pass 3: page numbers filled in
    convert(fodt, "pdf")
    pages2, total = find_pages(b, OUT / f"{NAME}.pdf")
    if pages2 != pages:
        print("  page numbers moved; rebuilding once more", file=sys.stderr)
        b, fodt = build(pages2, prior)
        convert(fodt, "pdf")
    convert(fodt, "docx")
    print(f"{OUT / NAME}.pdf: {total} pages, {len(b.figures)} figures, {len(b.tables)} tables")


if __name__ == "__main__":
    main()
