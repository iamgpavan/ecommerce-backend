"""Tiny SVG drawing helpers used by generate.py (standard library only)."""
from xml.sax.saxutils import escape

FONT = "Helvetica, Arial, sans-serif"
MONO = "Menlo, Consolas, monospace"
INK = "#1f2933"
MUTED = "#52606d"
LINE = "#3e4c59"

PALETTE = {
    "service": ("#e3f2fd", "#1565c0"),
    "infra": ("#fff3e0", "#e65100"),
    "data": ("#e8f5e9", "#2e7d32"),
    "edge": ("#f3e5f5", "#6a1b9a"),
    "external": ("#eceff1", "#455a64"),
    "plain": ("#ffffff", "#3e4c59"),
    "note": ("#fffde7", "#b59f00"),
}


def text_width(text, size, mono=False):
    return len(text) * size * (0.61 if mono else 0.56)


class Svg:
    def __init__(self, width, height, title=None):
        self.w, self.h = width, height
        self.parts = []
        self.title = title

    def add(self, s):
        self.parts.append(s)

    # ---------------------------------------------------------------- primitives
    def rect(self, x, y, w, h, fill="#fff", stroke=LINE, rx=6, sw=1.4, dash=None):
        d = f' stroke-dasharray="{dash}"' if dash else ""
        self.add(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{rx}" fill="{fill}" '
                 f'stroke="{stroke}" stroke-width="{sw}"{d}/>')

    def text(self, x, y, s, size=13, anchor="middle", weight="normal", color=INK, mono=False, italic=False):
        style = ' font-style="italic"' if italic else ""
        self.add(f'<text x="{x}" y="{y}" font-family="{MONO if mono else FONT}" font-size="{size}" '
                 f'text-anchor="{anchor}" font-weight="{weight}" fill="{color}"{style}>{escape(s)}</text>')

    def line(self, x1, y1, x2, y2, color=LINE, sw=1.4, dash=None, arrow=True, both=False):
        d = f' stroke-dasharray="{dash}"' if dash else ""
        m = ' marker-end="url(#arrow)"' if arrow else ""
        m += ' marker-start="url(#arrowStart)"' if both else ""
        self.add(f'<line x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}" stroke="{color}" stroke-width="{sw}"{d}{m}/>')

    def path(self, points, color=LINE, sw=1.4, dash=None, arrow=True, marker="arrow"):
        d = f' stroke-dasharray="{dash}"' if dash else ""
        m = f' marker-end="url(#{marker})"' if arrow else ""
        pts = " ".join(f"{x},{y}" for x, y in points)
        self.add(f'<polyline points="{pts}" fill="none" stroke="{color}" stroke-width="{sw}"{d}{m}/>')

    def label(self, x, y, s, size=11, color=MUTED, bg=True, anchor="middle"):
        if bg:
            w = text_width(s, size) + 8
            x0 = x - w / 2 if anchor == "middle" else (x if anchor == "start" else x - w)
            self.add(f'<rect x="{x0}" y="{y - size}" width="{w}" height="{size + 5}" fill="#ffffff" opacity="0.92"/>')
        self.text(x if anchor == "middle" else (x + 4 if anchor == "start" else x - 4), y, s, size=size,
                  color=color, anchor=anchor)

    # ---------------------------------------------------------------- shapes
    def box(self, x, y, w, h, title, kind="service", sub=None, size=14):
        fill, stroke = PALETTE[kind]
        self.rect(x, y, w, h, fill=fill, stroke=stroke)
        lines = [title] + (sub if isinstance(sub, list) else ([sub] if sub else []))
        total = size + (len(lines) - 1) * (size - 2) * 1.25
        cy = y + h / 2 - total / 2 + size * 0.85
        self.text(x + w / 2, cy, title, size=size, weight="bold", color=stroke)
        for i, s in enumerate(lines[1:]):
            self.text(x + w / 2, cy + (i + 1) * (size - 2) * 1.25, s, size=size - 3, color=MUTED)
        return (x, y, w, h)

    def cylinder(self, x, y, w, h, title, sub=None, kind="data"):
        fill, stroke = PALETTE[kind]
        e = 9
        self.add(f'<path d="M{x},{y + e} A{w / 2},{e} 0 0,1 {x + w},{y + e} L{x + w},{y + h - e} '
                 f'A{w / 2},{e} 0 0,1 {x},{y + h - e} Z" fill="{fill}" stroke="{stroke}" stroke-width="1.4"/>')
        self.add(f'<path d="M{x},{y + e} A{w / 2},{e} 0 0,0 {x + w},{y + e}" fill="none" stroke="{stroke}" '
                 f'stroke-width="1.4"/>')
        self.text(x + w / 2, y + h / 2 + 6, title, size=12, weight="bold", color=stroke)
        if sub:
            self.text(x + w / 2, y + h / 2 + 21, sub, size=10, color=MUTED)

    def group(self, x, y, w, h, title, color="#9aa5b1", fill="none"):
        self.rect(x, y, w, h, fill=fill, stroke=color, rx=10, dash="6 4", sw=1.2)
        self.text(x + 10, y + 18, title, size=12, anchor="start", weight="bold", color=MUTED)

    def actor(self, x, y, name):
        self.add(f'<circle cx="{x}" cy="{y}" r="11" fill="#fff" stroke="{INK}" stroke-width="1.6"/>')
        self.line(x, y + 11, x, y + 42, color=INK, arrow=False, sw=1.6)
        self.line(x - 18, y + 22, x + 18, y + 22, color=INK, arrow=False, sw=1.6)
        self.line(x, y + 42, x - 15, y + 64, color=INK, arrow=False, sw=1.6)
        self.line(x, y + 42, x + 15, y + 64, color=INK, arrow=False, sw=1.6)
        self.text(x, y + 82, name, size=13, weight="bold")

    def usecase(self, cx, cy, s, w=None):
        w = w or max(150, text_width(s, 12) + 34)
        self.add(f'<ellipse cx="{cx}" cy="{cy}" rx="{w / 2}" ry="19" fill="#e3f2fd" stroke="#1565c0" stroke-width="1.3"/>')
        self.text(cx, cy + 4, s, size=12)
        return w

    def uml_class(self, x, y, name, fields=(), methods=(), stereotype=None, w=None, kind="plain"):
        size = 11.5
        lh = 15
        rows = [name] + list(fields) + list(methods)
        w = w or max(text_width(r, size, mono=True) for r in rows) + 22
        head = 26 + (13 if stereotype else 0)
        fh = max(1, len(fields)) * lh + 8
        mh = (len(methods) * lh + 8) if methods else 0
        h = head + fh + mh
        fill, stroke = PALETTE[kind] if kind != "plain" else ("#ffffff", "#1565c0")
        self.rect(x, y, w, h, fill="#ffffff", stroke=stroke, rx=3)
        self.rect(x, y, w, head, fill="#e3f2fd", stroke=stroke, rx=3)
        if stereotype:
            self.text(x + w / 2, y + 14, f"«{stereotype}»", size=10, color=MUTED, italic=True)
            self.text(x + w / 2, y + 31, name, size=13, weight="bold")
        else:
            self.text(x + w / 2, y + 18, name, size=13, weight="bold")
        cy = y + head + 4
        for f in fields:
            cy += lh
            self.text(x + 8, cy - 3, f, size=size, anchor="start", mono=True)
        if methods:
            self.line(x, y + head + fh, x + w, y + head + fh, color=stroke, arrow=False, sw=1)
            cy = y + head + fh + 4
            for m in methods:
                cy += lh
                self.text(x + 8, cy - 3, m, size=size, anchor="start", mono=True)
        return (x, y, w, h)

    def table(self, x, y, name, columns, w=None):
        """ER-style table: columns are (name, type, flag) with flag in {'PK','FK','UK','PK,FK',''}."""
        size = 11
        lh = 16
        w = w or max([text_width(name, 13) + 20] +
                     [text_width(f"{c[2]:<5} {c[0]}  {c[1]}", size, mono=True) + 20 for c in columns])
        h = 26 + len(columns) * lh + 6
        self.rect(x, y, w, h, fill="#ffffff", stroke="#2e7d32", rx=3)
        self.rect(x, y, w, 26, fill="#e8f5e9", stroke="#2e7d32", rx=3)
        self.text(x + w / 2, y + 18, name, size=13, weight="bold", color="#1b5e20")
        cy = y + 26
        for cname, ctype, flag in columns:
            cy += lh
            weight = "bold" if "PK" in flag else "normal"
            self.text(x + 8, cy - 3, f"{flag:<5}", size=size, anchor="start", mono=True, color="#b71c1c" if flag else MUTED)
            self.text(x + 48, cy - 3, cname, size=size, anchor="start", mono=True, weight=weight)
            self.text(x + w - 8, cy - 3, ctype, size=size - 1, anchor="end", mono=True, color=MUTED)
        return (x, y, w, h)

    # ---------------------------------------------------------------- output
    def render(self):
        defs = (
            '<defs>'
            f'<marker id="arrow" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="8" markerHeight="8" '
            f'orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10 z" fill="{LINE}"/></marker>'
            f'<marker id="arrowStart" viewBox="0 0 10 10" refX="1" refY="5" markerWidth="8" markerHeight="8" '
            f'orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10 z" fill="{LINE}"/></marker>'
            f'<marker id="open" viewBox="0 0 12 12" refX="11" refY="6" markerWidth="9" markerHeight="9" '
            f'orient="auto"><path d="M0,0 L11,6 L0,12" fill="none" stroke="{LINE}" stroke-width="1.4"/></marker>'
            f'<marker id="triangle" viewBox="0 0 12 12" refX="11" refY="6" markerWidth="12" markerHeight="12" '
            f'orient="auto"><path d="M0,0 L11,6 L0,12 z" fill="#fff" stroke="{LINE}" stroke-width="1.2"/></marker>'
            f'<marker id="diamond" viewBox="0 0 14 10" refX="13" refY="5" markerWidth="14" markerHeight="10" '
            f'orient="auto"><path d="M0,5 L7,0 L14,5 L7,10 z" fill="{LINE}"/></marker>'
            '</defs>'
        )
        return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{self.w}" height="{self.h}" '
                f'viewBox="0 0 {self.w} {self.h}">{defs}'
                f'<rect width="100%" height="100%" fill="#ffffff"/>' + "".join(self.parts) + "</svg>\n")

    def save(self, path):
        with open(path, "w", encoding="utf-8") as f:
            f.write(self.render())
