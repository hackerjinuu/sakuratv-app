#!/usr/bin/env python3
"""
Builds "Sakura Display", SakuraTV's own display typeface, from code.

Every glyph is drawn from centre-line strokes (straight runs joined by circular
corners) that are offset into outlines, plus a few rectangles, rings and the
signature sakura petal used for dots. The style is a bold, slightly condensed,
soft-cornered geometric sans with angled-cut terminals.

    python build_display_font.py --out <res/font dir> --specimen <png>

Needs fontTools (and Pillow for the specimen).
"""
import argparse
import math
import os
import unicodedata

from fontTools.feaLib.builder import addOpenTypeFeaturesFromString
from fontTools.fontBuilder import FontBuilder
from fontTools.pens.boundsPen import BoundsPen
from fontTools.pens.t2CharStringPen import T2CharStringPen

UPM = 1000
H = 700      # cap height
X = 530      # x-height
ASC = 740    # ascender (b d f h k l t)
DSC = -190   # descender (g j p q y)

HZ = (1.0, 0.0)        # horizontal cut
CUT = (0.32, 1.0)      # angled terminal, top-right
CUTB = (-0.32, 1.0)    # angled terminal, bottom-right


# ---------------------------------------------------------------- vectors
def add(a, b): return (a[0] + b[0], a[1] + b[1])
def sub(a, b): return (a[0] - b[0], a[1] - b[1])
def mul(a, s): return (a[0] * s, a[1] * s)
def dot(a, b): return a[0] * b[0] + a[1] * b[1]
def cross(a, b): return a[0] * b[1] - a[1] * b[0]
def left(d): return (-d[1], d[0])
def length(a): return math.hypot(a[0], a[1])


def norm(a):
    l = length(a)
    return (a[0] / l, a[1] / l)


def arc_segments(c, radius, phi0, sweep):
    """Cubic segments of a circular arc, as ('C', p0, c1, c2, p1)."""
    if radius < 1e-6 or abs(sweep) < 1e-9:
        return []
    n = max(1, int(math.ceil(abs(sweep) / (math.pi / 2) - 1e-9)))
    step = sweep / n
    k = 4.0 / 3.0 * math.tan(step / 4.0)
    segs = []
    for i in range(n):
        a0 = phi0 + step * i
        a1 = a0 + step
        p0 = (c[0] + radius * math.cos(a0), c[1] + radius * math.sin(a0))
        p1 = (c[0] + radius * math.cos(a1), c[1] + radius * math.sin(a1))
        c1 = (p0[0] - k * radius * math.sin(a0), p0[1] + k * radius * math.cos(a0))
        c2 = (p1[0] + k * radius * math.sin(a1), p1[1] - k * radius * math.cos(a1))
        segs.append(('C', p0, c1, c2, p1))
    return segs


def reverse_segments(segs):
    out = []
    for s in reversed(segs):
        if s[0] == 'L':
            out.append(('L', s[2], s[1]))
        else:
            out.append(('C', s[4], s[3], s[2], s[1]))
    return out


def contour_area(segs):
    pts = []
    for s in segs:
        pts.extend(s[1:])
    a = 0.0
    for i in range(len(pts)):
        x0, y0 = pts[i]
        x1, y1 = pts[(i + 1) % len(pts)]
        a += x0 * y1 - x1 * y0
    return a / 2.0


def transform_segments(segs, fn):
    return [(s[0],) + tuple(fn(p) for p in s[1:]) for s in segs]


class Glyph:
    """A glyph under construction: a list of closed contours (lists of segments)."""

    def __init__(self, w, name='?'):
        self.w = w
        self.h = w / 2.0
        self.wb = w * 0.88          # horizontal bars are a touch lighter
        self.contours = []
        self.name = name

    # Each drawing call adds one "shape"; its biggest contour is made
    # counter-clockwise (PostScript convention), the rest follow along.
    def _shape(self, contours):
        contours = [c for c in contours if c]
        if not contours:
            return
        big = max(contours, key=lambda c: abs(contour_area(c)))
        if contour_area(big) < 0:
            contours = [reverse_segments(c) for c in contours]
        self.contours.extend(contours)

    def extend(self, other, dx=0.0, dy=0.0):
        for c in other.contours:
            self.contours.append(transform_segments(c, lambda p: (p[0] + dx, p[1] + dy)))

    # ----------------------------------------------------------- primitives
    def poly(self, pts):
        segs = [('L', pts[i], pts[(i + 1) % len(pts)]) for i in range(len(pts))]
        self._shape([segs])

    def rect(self, x0, y0, x1, y1):
        self.poly([(x0, y0), (x1, y0), (x1, y1), (x0, y1)])

    def bar(self, x0, x1, yc, t=None):
        t = t or self.wb
        self.rect(x0, yc - t / 2.0, x1, yc + t / 2.0)

    def ring(self, x0, y0, x1, y1, R, w=None):
        """Rounded-rectangle ring by its outer box and outer corner radius."""
        w = w or self.w
        h = w / 2.0
        r = R - h
        pts = [(x0 + h, y0 + h), (x1 - h, y0 + h), (x1 - h, y1 - h), (x0 + h, y1 - h)]
        self.stroke(pts, r=r, closed=True, w=w)

    def petal(self, cx, cy, S, ang=0.0):
        """The sakura petal: pointed base, notched top. (cx, cy) is its centre."""
        P = [
            ('C', (0, 0), (0.22 * S, 0.04 * S), (0.45 * S, 0.30 * S), (0.45 * S, 0.58 * S)),
            ('C', (0.45 * S, 0.58 * S), (0.45 * S, 0.80 * S), (0.34 * S, 0.97 * S), (0.20 * S, 1.0 * S)),
            ('L', (0.20 * S, 1.0 * S), (0, 0.83 * S)),
            ('L', (0, 0.83 * S), (-0.20 * S, 1.0 * S)),
            ('C', (-0.20 * S, 1.0 * S), (-0.34 * S, 0.97 * S), (-0.45 * S, 0.80 * S), (-0.45 * S, 0.58 * S)),
            ('C', (-0.45 * S, 0.58 * S), (-0.45 * S, 0.30 * S), (-0.22 * S, 0.04 * S), (0, 0)),
        ]
        a = math.radians(ang)
        ca, sa = math.cos(a), math.sin(a)

        def tf(p):
            x, y = p[0], p[1] - 0.5 * S
            return (cx + x * ca - y * sa, cy + x * sa + y * ca)

        self._shape([transform_segments(P, tf)])

    def star(self, cx, cy, R, ratio=0.42):
        pts = []
        for i in range(10):
            rad = R if i % 2 == 0 else R * ratio
            a = math.pi / 2 + i * math.pi / 5
            pts.append((cx + rad * math.cos(a), cy + rad * math.sin(a)))
        self.poly(pts)

    def stroke(self, pts, r=None, caps=(None, None), closed=False, w=None):
        """
        A constant-width stroke along a centre line. Corners are circular with
        centre-line radius r (scalar or one value per corner); r is never less
        than half the width, so inner edges never fold over. caps: direction of
        the cut at each open end (None = square to the stroke).
        """
        w = w or self.w
        h = w / 2.0
        n = len(pts)
        corners = list(range(n)) if closed else list(range(1, n - 1))
        if r is None:
            r = h
        if isinstance(r, (int, float)):
            radii = {i: r for i in corners}
        else:
            radii = dict(zip(corners, r))

        fil = {}
        for i in corners:
            p0, p1, p2 = pts[i - 1], pts[i], pts[(i + 1) % n]
            d1, d2 = norm(sub(p1, p0)), norm(sub(p2, p1))
            th = math.acos(max(-1.0, min(1.0, dot(d1, d2))))
            if th < 1e-4:
                fil[i] = None
                continue
            rr = max(radii[i], h)
            t = rr * math.tan(th / 2.0)
            A, B = sub(p1, mul(d1, t)), add(p1, mul(d2, t))
            tau = 1 if cross(d1, d2) > 0 else -1
            C = add(A, mul(left(d1), rr * tau))
            fil[i] = (A, B, C, rr, tau, th)

        def after(i):
            f = fil.get(i)
            return f[1] if f else pts[i]

        def before(i):
            f = fil.get(i)
            return f[0] if f else pts[i]

        pieces = []
        segcount = n if closed else n - 1
        for i in range(segcount):
            j = (i + 1) % n
            d = norm(sub(pts[j], pts[i]))
            if (closed or i > 0) and fil.get(i):
                pieces.append(('A',) + fil[i])
            a = pts[0] if (not closed and i == 0) else after(i)
            b = pts[-1] if (not closed and i == n - 2) else before(j)
            if dot(sub(b, a), d) < -0.5:
                print(f'  warning: {self.name}: corner radii overrun segment {i}')
            pieces.append(('L', a, b, d))

        def side(o):
            segs = []
            for p in pieces:
                if p[0] == 'L':
                    _, a, b, d = p
                    off = mul(left(d), o)
                    segs.append(('L', add(a, off), add(b, off)))
                else:
                    _, A, B, C, rr, tau, th = p
                    R = rr - o * tau
                    phi0 = math.atan2(A[1] - C[1], A[0] - C[0])
                    segs.extend(arc_segments(C, R, phi0, tau * th))
            return segs

        L, Rt = side(h), side(-h)
        if closed:
            self._shape([L, reverse_segments(Rt)])
            return

        def cut(segs, which, P, d, c, o):
            if c is None:
                return
            off = add(P, mul(left(d), o))
            den = cross(d, c)
            if abs(den) < 1e-9:
                return
            t = cross(sub(P, off), c) / den
            q = add(off, mul(d, t))
            s = segs[which]
            segs[which] = ('L', q, s[2]) if which == 0 else ('L', s[1], q)

        d0 = norm(sub(pts[1], pts[0]))
        dn = norm(sub(pts[-1], pts[-2]))
        for segs, o in ((L, h), (Rt, -h)):
            cut(segs, 0, pts[0], d0, caps[0], o)
            cut(segs, -1, pts[-1], dn, caps[1], o)
        contour = list(L)
        contour.append(('L', L[-1][-1], Rt[-1][-1]))
        contour.extend(reverse_segments(Rt))
        contour.append(('L', Rt[0][1], L[0][1]))
        self._shape([contour])


# ------------------------------------------------------------------ glyphs
GLYPHS = {}   # name -> (codepoint, draw(g), lsb, rsb, fixed advance or None)


def glyph(name, uni, lsb=50, rsb=50, adv=None):
    def deco(fn):
        GLYPHS[name] = (uni, fn, lsb, rsb, adv)
        return fn
    return deco


RL = 135   # centre-line radius of lowercase rounds
TAB = 620  # tabular figure advance


@glyph('A', 0x41, 16, 16)
def _A(g):
    h, W, a = g.h, 540, 58
    xl, top = h * 1.2, H - h
    g.stroke([(xl, 0), (W / 2 - a, top), (W / 2 + a, top), (W - xl, 0)], r=h, caps=(HZ, HZ))
    yb = H * 0.27
    f = yb / top
    g.bar(xl + (W / 2 - a - xl) * f, (W - xl) - ((W - xl) - (W / 2 + a)) * f, yb)


@glyph('B', 0x42, 56, 40)
def _B(g):
    h, ym = g.h, H * 0.54
    g.rect(0, 0, g.w, H)
    g.stroke([(h, H - h), (470 - h, H - h), (470 - h, ym), (h, ym)], r=min(130, ((H - h) - ym) / 2))
    g.stroke([(h, ym), (510 - h, ym), (510 - h, h), (h, h)], r=min(155, (ym - h) / 2))


@glyph('C', 0x43, 40, 28)
def _C(g):
    h, W = g.h, 520
    g.stroke([(W - 8, H - h), (h, H - h), (h, h), (W - 8, h)], r=200, caps=(CUT, CUTB))


@glyph('D', 0x44, 56, 40)
def _D(g):
    h, W = g.h, 540
    g.rect(0, 0, g.w, H)
    g.stroke([(h, H - h), (W - h, H - h), (W - h, h), (h, h)], r=200)


@glyph('E', 0x45, 56, 34)
def _E(g):
    h, W = g.h, 440
    g.stroke([(W, H - h), (h, H - h), (h, h), (W, h)], r=h)
    g.bar(h, W - 50, H * 0.52)


@glyph('F', 0x46, 56, 30)
def _F(g):
    h, W = g.h, 430
    g.stroke([(W, H - h), (h, H - h), (h, 0)], r=h)
    g.bar(h, W - 55, H * 0.5)


@glyph('G', 0x47, 40, 50)
def _G(g):
    h, W, Hg = g.h, 540, H * 0.47
    g.stroke([(W - 8, H - h), (h, H - h), (h, h), (W - h, h), (W - h, Hg)], r=[200, 200, 150], caps=(CUT, HZ))
    g.rect(W - 215, Hg - g.wb, W, Hg)


@glyph('H', 0x48, 56, 56)
def _H(g):
    h, W = g.h, 540
    g.rect(0, 0, g.w, H)
    g.rect(W - g.w, 0, W, H)
    g.bar(h, W - h, H * 0.5)


@glyph('I', 0x49, 56, 56)
def _I(g):
    g.rect(0, 0, g.w, H)


@glyph('J', 0x4A, 28, 56)
def _J(g):
    h, W = g.h, 440
    g.stroke([(W - h, H), (W - h, h), (h, h), (h, 235)], r=150)


@glyph('K', 0x4B, 56, 14)
def _K(g):
    h, W = g.h, 520
    g.rect(0, 0, g.w, H)
    s, e = (h + 18, H * 0.30), (W - h, H)
    g.stroke([s, e], caps=(None, HZ))
    t = 0.36
    j = (s[0] + (e[0] - s[0]) * t, s[1] + (e[1] - s[1]) * t)
    g.stroke([j, (W - h, 0)], caps=(None, HZ))


@glyph('L', 0x4C, 56, 24)
def _L(g):
    h = g.h
    g.stroke([(h, H), (h, h), (420, h)], r=h)


@glyph('M', 0x4D, 56, 56)
def _M(g):
    h, W = g.h, 660
    g.rect(0, 0, g.w, H)
    g.rect(W - g.w, 0, W, H)
    g.stroke([(h, H), (W / 2, H * 0.28), (W - h, H)], r=h, caps=(HZ, HZ))


@glyph('N', 0x4E, 56, 56)
def _N(g):
    h, W = g.h, 540
    g.rect(0, 0, g.w, H)
    g.rect(W - g.w, 0, W, H)
    g.stroke([(h * 1.1, H), (W - h * 1.1, 0)], caps=(HZ, HZ))


@glyph('O', 0x4F, 38, 38)
def _O(g):
    g.ring(0, 0, 560, H, 250)


@glyph('P', 0x50, 56, 30)
def _P(g):
    h, W, yp = g.h, 500, H * 0.40
    g.rect(0, 0, g.w, H)
    g.stroke([(h, H - h), (W - h, H - h), (W - h, yp), (h, yp)], r=min(170, ((H - h) - yp) / 2))


@glyph('Q', 0x51, 38, 20)
def _Q(g):
    W = 560
    g.ring(0, 0, W, H, 250)
    g.stroke([(W * 0.60, H * 0.22), (W + 30, -70)], caps=(None, HZ))


@glyph('R', 0x52, 56, 18)
def _R(g):
    h, W, yp = g.h, 520, H * 0.42
    g.rect(0, 0, g.w, H)
    g.stroke([(h, H - h), (500 - h, H - h), (500 - h, yp), (h, yp)], r=min(165, ((H - h) - yp) / 2))
    g.stroke([(W * 0.42, yp), (W - h * 1.05, 0)], caps=(None, HZ))


@glyph('S', 0x53, 32, 32)
def _S(g):
    h, W, ym = g.h, 500, H * 0.52
    r1, r2 = min(135, ((H - h) - ym) / 2), min(150, (ym - h) / 2)
    g.stroke([(W - 8, H - h), (h, H - h), (h, ym), (W - h, ym), (W - h, h), (8, h)],
             r=[r1, r1, r2, r2], caps=(CUT, CUTB))


@glyph('T', 0x54, 16, 16)
def _T(g):
    h, W = g.h, 480
    g.rect(0, H - g.w, W, H)
    g.rect(W / 2 - h, 0, W / 2 + h, H)


@glyph('U', 0x55, 52, 52)
def _U(g):
    h, W = g.h, 540
    g.stroke([(h, H), (h, h), (W - h, h), (W - h, H)], r=200)


@glyph('V', 0x56, 14, 14)
def _V(g):
    h, W = g.h, 540
    g.stroke([(h * 1.2, H), (W / 2 - 55, h), (W / 2 + 55, h), (W - h * 1.2, H)], r=h, caps=(HZ, HZ))


@glyph('W', 0x57, 14, 14)
def _W(g):
    h, W, a = g.h, 780, 52
    x1, x3, xm = W * 0.29, W * 0.71, W / 2
    g.stroke([(h * 1.2, H), (x1 - a, h), (x1 + a, h), (xm, H * 0.80), (x3 - a, h), (x3 + a, h), (W - h * 1.2, H)],
             r=h, caps=(HZ, HZ))


@glyph('X', 0x58, 14, 14)
def _X(g):
    h, W = g.h, 520
    g.stroke([(h * 1.1, H), (W - h * 1.1, 0)], caps=(HZ, HZ))
    g.stroke([(W - h * 1.1, H), (h * 1.1, 0)], caps=(HZ, HZ))


@glyph('Y', 0x59, 12, 12)
def _Y(g):
    h, W, yj = g.h, 540, H * 0.40
    g.stroke([(h * 1.1, H), (W / 2, yj), (W - h * 1.1, H)], r=h, caps=(HZ, HZ))
    g.rect(W / 2 - h, 0, W / 2 + h, yj + 90)


@glyph('Z', 0x5A, 30, 30)
def _Z(g):
    h, W = g.h, 480
    g.stroke([(0, H - h), (W - h * 0.7, H - h), (h * 0.7, h), (W, h)], r=h)


# --- lowercase
def _bowl(g, W=480):
    g.ring(0, 0, W, X, RL + g.h)


@glyph('a', 0x61, 36, 52)
def _a(g):
    _bowl(g)
    g.rect(480 - g.w, 0, 480, X)


@glyph('b', 0x62, 52, 36)
def _b(g):
    g.rect(0, 0, g.w, ASC)
    _bowl(g)


@glyph('c', 0x63, 36, 24)
def _c(g):
    h, W = g.h, 440
    g.stroke([(W - 8, X - h), (h, X - h), (h, h), (W - 8, h)], r=RL, caps=(CUT, CUTB))


@glyph('d', 0x64, 36, 52)
def _d(g):
    _bowl(g)
    g.rect(480 - g.w, 0, 480, ASC)


@glyph('e', 0x65, 36, 28)
def _e(g):
    h, W, ym = g.h, 480, X * 0.50
    g.stroke([(W - h, ym), (W - h, X - h), (h, X - h), (h, h), (W - 8, h)],
             r=[min(RL, (X - h) - ym), RL, RL], caps=(None, CUTB))
    g.bar(h, W, ym)


@glyph('f', 0x66, 18, -36)
def _f(g):
    h, xs = g.h, 30
    g.stroke([(330, ASC - h), (xs + h, ASC - h), (xs + h, 0)], r=140, caps=(CUT, None))
    g.rect(0, X - g.wb, 290, X)


@glyph('g', 0x67, 36, 52)
def _g(g):
    h, W = g.h, 480
    _bowl(g)
    g.stroke([(W - h, X), (W - h, DSC + h), (8, DSC + h)], r=RL, caps=(None, CUTB))


@glyph('h', 0x68, 52, 52)
def _h(g):
    h, W = g.h, 470
    g.rect(0, 0, g.w, ASC)
    g.stroke([(h, X - h), (W - h, X - h), (W - h, 0)], r=RL)


def _petal_dot(g, cx):
    g.petal(cx, X + 65 + 78, 156, -12)


@glyph('i', 0x69, 52, 52)
def _i(g):
    g.rect(0, 0, g.w, X)
    _petal_dot(g, g.h)


@glyph('dotlessi', 0x131, 52, 52)
def _dotlessi(g):
    g.rect(0, 0, g.w, X)


@glyph('j', 0x6A, -96, 52)
def _j(g):
    h, W = g.h, 250
    g.stroke([(W - h, X), (W - h, DSC + h), (0, DSC + h)], r=110, caps=(None, CUTB))
    _petal_dot(g, W - h)


@glyph('k', 0x6B, 52, 12)
def _k(g):
    h, W = g.h, 460
    g.rect(0, 0, g.w, ASC)
    s, e = (h + 15, X * 0.30), (W - h, X)
    g.stroke([s, e], caps=(None, HZ))
    t = 0.38
    j = (s[0] + (e[0] - s[0]) * t, s[1] + (e[1] - s[1]) * t)
    g.stroke([j, (W - h, 0)], caps=(None, HZ))


@glyph('l', 0x6C, 52, 18)
def _l(g):
    h = g.h
    g.stroke([(h, ASC), (h, h), (h + 150, h)], r=110, caps=(None, CUTB))


@glyph('m', 0x6D, 52, 52)
def _m(g):
    h, W = g.h, 740
    mid = W / 2
    g.rect(0, 0, g.w, X)
    g.stroke([(h, X - h), (mid, X - h), (mid, 0)], r=110)
    g.stroke([(mid - 70, X - h), (W - h, X - h), (W - h, 0)], r=110)


@glyph('n', 0x6E, 52, 52)
def _n(g):
    h, W = g.h, 470
    g.rect(0, 0, g.w, X)
    g.stroke([(h, X - h), (W - h, X - h), (W - h, 0)], r=RL)


@glyph('o', 0x6F, 36, 36)
def _o(g):
    _bowl(g)


@glyph('p', 0x70, 52, 36)
def _p(g):
    g.rect(0, DSC, g.w, X)
    _bowl(g)


@glyph('q', 0x71, 36, 52)
def _q(g):
    _bowl(g)
    g.rect(480 - g.w, DSC, 480, X)


@glyph('r', 0x72, 52, 10)
def _r(g):
    h, W = g.h, 330
    g.rect(0, 0, g.w, X)
    g.stroke([(h, X * 0.45), (h, X - h), (W, X - h)], r=125, caps=(None, CUT))


@glyph('s', 0x73, 28, 28)
def _s(g):
    h, W, ym = g.h, 430, X * 0.52
    r1, r2 = min(95, ((X - h) - ym) / 2), min(105, (ym - h) / 2)
    g.stroke([(W - 8, X - h), (h, X - h), (h, ym), (W - h, ym), (W - h, h), (8, h)],
             r=[r1, r1, r2, r2], caps=(CUT, CUTB))


@glyph('t', 0x74, 18, 14)
def _t(g):
    h, xs = g.h, 30
    g.stroke([(xs + h, ASC - 70), (xs + h, h), (310, h)], r=120, caps=(None, CUTB))
    g.rect(0, X - g.wb, 300, X)


@glyph('u', 0x75, 52, 52)
def _u(g):
    h, W = g.h, 470
    g.stroke([(h, X), (h, h), (W - h, h)], r=RL)
    g.rect(W - g.w, 0, W, X)


@glyph('v', 0x76, 12, 12)
def _v(g):
    h, W = g.h, 480
    g.stroke([(h * 1.2, X), (W / 2 - 50, h), (W / 2 + 50, h), (W - h * 1.2, X)], r=h, caps=(HZ, HZ))


@glyph('w', 0x77, 12, 12)
def _w(g):
    h, W, a = g.h, 700, 50
    x1, x3, xm = W * 0.29, W * 0.71, W / 2
    g.stroke([(h * 1.2, X), (x1 - a, h), (x1 + a, h), (xm, X * 0.80), (x3 - a, h), (x3 + a, h), (W - h * 1.2, X)],
             r=h, caps=(HZ, HZ))


@glyph('x', 0x78, 12, 12)
def _x(g):
    h, W = g.h, 470
    g.stroke([(h * 1.1, X), (W - h * 1.1, 0)], caps=(HZ, HZ))
    g.stroke([(W - h * 1.1, X), (h * 1.1, 0)], caps=(HZ, HZ))


@glyph('y', 0x79, 52, 52)
def _y(g):
    h, W = g.h, 470
    g.stroke([(h, X), (h, h), (W - h, h)], r=RL)
    g.stroke([(W - h, X), (W - h, DSC + h), (8, DSC + h)], r=RL, caps=(None, CUTB))


@glyph('z', 0x7A, 28, 28)
def _z(g):
    h, W = g.h, 420
    g.stroke([(0, X - h), (W - h * 0.7, X - h), (h * 0.7, h), (W, h)], r=h)


# --- tabular lining figures
FW = 520


@glyph('zero', 0x30, adv=TAB)
def _0(g):
    g.ring(0, 0, FW, H, 230)


@glyph('one', 0x31, adv=TAB)
def _1(g):
    h, xs = g.h, 260
    g.rect(xs - h, 0, xs + h, H)
    g.stroke([(xs - 190, H - 215), (xs - 25, H)], caps=(None, HZ))


@glyph('two', 0x32, adv=TAB)
def _2(g):
    h, W, ym = g.h, FW, H * 0.52
    r = min(130, ((H - h) - ym) / 2)
    g.stroke([(8, H - h), (W - h, H - h), (W - h, ym), (h, ym), (h, h), (W, h)], r=[r, r, 130, h], caps=(CUT, None))


@glyph('three', 0x33, adv=TAB)
def _3(g):
    h, W, ym = g.h, FW, H * 0.52
    g.stroke([(8, H - h), (W - h, H - h), (W - h, h), (8, h)], r=200, caps=(CUT, CUTB))
    g.bar(150, W - h, ym)


@glyph('four', 0x34, adv=TAB)
def _4(g):
    h, W, y4 = g.h, 540, H * 0.30
    g.stroke([(h, H), (h, y4), (W, y4)], r=h)
    g.rect(W - 200, 0, W - 200 + g.w, H * 0.72)


@glyph('five', 0x35, adv=TAB)
def _5(g):
    h, W, ym = g.h, FW, H * 0.55
    r5 = min(150, (ym - h) / 2)
    g.stroke([(W - 8, H - h), (h, H - h), (h, ym), (W - h, ym), (W - h, h), (8, h)],
             r=[h, h, r5, r5], caps=(None, CUTB))


@glyph('six', 0x36, adv=TAB)
def _6(g):
    h, W = g.h, FW
    g.ring(0, 0, W, 430, 200)
    g.stroke([(W - 8, H - h), (h, H - h), (h, 215)], r=200, caps=(CUT, None))


@glyph('seven', 0x37, adv=TAB)
def _7(g):
    h, W = g.h, FW
    g.stroke([(0, H - h), (W - h * 0.6, H - h), (W * 0.30, 0)], r=h, caps=(None, HZ))


@glyph('eight', 0x38, adv=TAB)
def _8(g):
    h, W, y8 = g.h, FW, H * 0.55
    g.ring(0, 0, W, y8 + h, h + min(148, (y8 - h) / 2))
    g.ring(30, y8 - h, W - 30, H, h + min(118, (H - y8 - h) / 2))


@glyph('nine', 0x39, adv=TAB)
def _9(g):
    h, W = g.h, FW
    g.ring(0, H - 430, W, H, 200)
    g.stroke([(W - h, 485), (W - h, h), (8, h)], r=200, caps=(None, CUTB))


# --- punctuation & symbols
def _pdot(g, cx, cy, S=156):
    g.petal(cx, cy, S, 0)


@glyph('space', 0x20)
def _space(g):
    pass


@glyph('uni00A0', 0xA0)
def _nbsp(g):
    pass


@glyph('period', 0x2E, 40, 40)
def _period(g):
    _pdot(g, 0, 78)


@glyph('comma', 0x2C, 40, 40)
def _comma(g):
    g.stroke([(60, 150), (10, -120)], caps=(HZ, HZ), w=g.w * 0.9)


@glyph('colon', 0x3A, 40, 40)
def _colon(g):
    _pdot(g, 0, 78)
    _pdot(g, 0, X - 78)


@glyph('semicolon', 0x3B, 40, 40)
def _semicolon(g):
    g.stroke([(60, 150), (10, -120)], caps=(HZ, HZ), w=g.w * 0.9)
    _pdot(g, 50, X - 78)


@glyph('exclam', 0x21, 50, 50)
def _exclam(g):
    g.rect(0, 235, g.w, H)
    _pdot(g, g.h, 78)


@glyph('question', 0x3F, 30, 40)
def _question(g):
    h, W, yq, xq = g.h, 460, H * 0.52, 200
    g.stroke([(8, H - h), (W - h, H - h), (W - h, yq), (xq, yq), (xq, 235)], r=[130, 130, h], caps=(CUT, None))
    _pdot(g, xq, 78)


@glyph('quotesingle', 0x27, 50, 50)
def _quotesingle(g):
    g.rect(0, H - 240, g.w * 0.8, H)


@glyph('quotedbl', 0x22, 50, 50)
def _quotedbl(g):
    q = g.w * 0.8
    g.rect(0, H - 240, q, H)
    g.rect(q + 70, H - 240, 2 * q + 70, H)


def _tick(g, dx=0):
    g.stroke([(70 + dx, H + 10), (25 + dx, H - 230)], caps=(HZ, HZ), w=g.w * 0.85)


@glyph('quoteright', 0x2019, 40, 40)
def _qr(g):
    _tick(g)


@glyph('quoteleft', 0x2018, 40, 40)
def _ql(g):
    _tick(g)


@glyph('quotedblright', 0x201D, 40, 40)
def _qdr(g):
    _tick(g)
    _tick(g, 150)


@glyph('quotedblleft', 0x201C, 40, 40)
def _qdl(g):
    _tick(g)
    _tick(g, 150)


@glyph('hyphen', 0x2D, 40, 40)
def _hyphen(g):
    g.bar(0, 270, X * 0.50)


@glyph('endash', 0x2013, 30, 30)
def _endash(g):
    g.bar(0, 500, X * 0.50)


@glyph('emdash', 0x2014, 30, 30)
def _emdash(g):
    g.bar(0, 900, X * 0.50)


@glyph('ampersand', 0x26, 36, 10)
def _amp(g):
    h = g.h
    g.ring(0, 0, 430, 440, h + 140)
    g.ring(40, 380, 340, H, h + min(80, (300 - g.w) / 2))
    g.stroke([(40 + h, 520), (580, 0)], caps=(None, HZ))


@glyph('parenleft', 0x28, 60, 24)
def _parenleft(g):
    h, W = g.h, 205
    r = W - h - 4
    g.stroke([(W, ASC + 20), (h, ASC + 20), (h, DSC + 40), (W, DSC + 40)], r=r, caps=(CUT, CUTB))


@glyph('parenright', 0x29, 24, 60)
def _parenright(g):
    h, W = g.h, 205
    r = W - h - 4
    g.stroke([(0, ASC + 20), (W - h, ASC + 20), (W - h, DSC + 40), (0, DSC + 40)], r=r,
             caps=((-0.32, 1.0), (0.32, 1.0)))


@glyph('slash', 0x2F, 10, 10)
def _slash(g):
    g.stroke([(0, -110), (380, H + 30)], caps=(HZ, HZ))


@glyph('numbersign', 0x23, 20, 20)
def _numbersign(g):
    w = g.w * 0.85
    g.stroke([(150, 0), (240, H)], caps=(HZ, HZ), w=w)
    g.stroke([(350, 0), (440, H)], caps=(HZ, HZ), w=w)
    g.bar(20, 560, H * 0.33, t=g.wb * 0.85)
    g.bar(40, 580, H * 0.67, t=g.wb * 0.85)


@glyph('plus', 0x2B, 40, 40)
def _plus(g):
    h = g.h
    g.bar(30, 450, 330)
    g.rect(240 - h, 120, 240 + h, 540)


@glyph('percent', 0x25, 30, 30)
def _percent(g):
    w = g.w * 0.8
    g.ring(0, 390, 260, H, w / 2 + 75, w=w)
    g.ring(300, 0, 560, 310, w / 2 + 75, w=w)
    g.stroke([(80, 0), (480, H)], caps=(HZ, HZ), w=w)


@glyph('uni2605', 0x2605, 30, 30)
def _star(g):
    g.star(300, 330, 310)


@glyph('periodcentered', 0xB7, 50, 50)
def _middot(g):
    _pdot(g, 0, X * 0.52, 130)


# --- accents (drawn onto a base glyph)
def acc_acute(g, cx, yb):
    g.stroke([(cx - 50, yb), (cx + 55, yb + 150)], caps=(HZ, HZ), w=g.w * 0.8)


def acc_grave(g, cx, yb):
    g.stroke([(cx + 50, yb), (cx - 55, yb + 150)], caps=(HZ, HZ), w=g.w * 0.8)


def acc_circumflex(g, cx, yb):
    w = g.w * 0.75
    g.stroke([(cx - 115, yb), (cx, yb + 140), (cx + 115, yb)], r=w / 2, caps=(HZ, HZ), w=w)


def acc_tilde(g, cx, yb):
    w = g.w * 0.7
    g.stroke([(cx - 135, yb + 15), (cx - 55, yb + 105), (cx + 55, yb + 25), (cx + 135, yb + 115)], r=w / 2, w=w)


def acc_macron(g, cx, yb):
    g.bar(cx - 115, cx + 115, yb + 50, t=g.w * 0.75)


def acc_dieresis(g, cx, yb):
    g.petal(cx - 88, yb + 62, 124)
    g.petal(cx + 88, yb + 62, 124)


def acc_ring(g, cx, yb):
    w = g.w * 0.6
    g.ring(cx - 90, yb, cx + 90, yb + 180, w / 2 + min(50, (180 - w) / 2 - 2), w=w)


def acc_cedilla(g, cx, yb):
    w = g.w * 0.7
    g.stroke([(cx + 5, 30), (cx + 5, -75), (cx - 90, -75)], r=w / 2 + 25, caps=(None, CUTB), w=w)


MARKS = {0x300: acc_grave, 0x301: acc_acute, 0x302: acc_circumflex, 0x303: acc_tilde, 0x304: acc_macron,
         0x308: acc_dieresis, 0x30A: acc_ring, 0x327: acc_cedilla}
ACCENTED = "àáâãäåèéêëìíîïñòóôõöùúûüýÿçāēīōū" "ÀÁÂÃÄÅÈÉÊËÌÍÎÏÑÒÓÔÕÖÙÚÛÜÝÇĀĒĪŌŪ"


# ------------------------------------------------------------------- build
def glyph_bounds(g):
    pen = BoundsPen(None)
    draw(g, pen)
    return pen.bounds


def draw(g, pen):
    for c in g.contours:
        segs = [s for s in c if not (s[0] == 'L' and length(sub(s[2], s[1])) < 0.5)]
        if not segs:
            continue
        rp = lambda p: (round(p[0]), round(p[1]))
        pen.moveTo(rp(segs[0][1]))
        for s in segs:
            if s[0] == 'L':
                pen.lineTo(rp(s[2]))
            else:
                pen.curveTo(rp(s[2]), rp(s[3]), rp(s[4]))
        pen.closePath()


def build_all(w):
    built = {}   # name -> (uni, Glyph, lsb, rsb, adv)
    for name, (uni, fn, lsb, rsb, adv) in GLYPHS.items():
        g = Glyph(w, name)
        fn(g)
        built[name] = (uni, g, lsb, rsb, adv)
    name_of = {v[0]: k for k, v in built.items()}
    for ch in ACCENTED:
        base_ch, *marks = unicodedata.normalize('NFD', ch)
        base_name = 'dotlessi' if base_ch == 'i' else name_of[ord(base_ch)]
        buni, bg, lsb, rsb, adv = built[base_name]
        g = Glyph(w, ch)
        g.extend(bg)
        b = glyph_bounds(bg)
        cx = (b[0] + b[2]) / 2.0
        if base_ch in 'jiy' or base_ch.islower():
            # centre over the bowl/stem, not the descender hook
            if base_ch == 'y':
                cx = (b[0] + b[2]) / 2.0
        yb = (H + 55) if base_ch.isupper() else (X + 70)
        for m in marks:
            MARKS[ord(m)](g, cx, yb)
        built['uni%04X' % ord(ch)] = (ord(ch), g, lsb, rsb, adv)
    return built


KERN = """
A V -50; A W -40; A Y -60; A T -60; A v -30; A y -30; A w -25;
F A -40; F period -70; F comma -70; F a -20;
L T -70; L V -60; L W -45; L Y -70; L quoteright -70; L quotesingle -70;
P A -40; P period -90; P comma -90; P a -15;
T A -60; T o -55; T a -55; T e -55; T r -40; T u -40; T y -35; T period -60; T comma -60; T colon -30;
V A -50; V o -40; V a -40; V e -40; V period -60; V comma -60;
W A -40; W o -30; W a -30; W e -30; W period -45;
Y A -60; Y o -60; Y a -60; Y e -60; Y period -70; Y comma -70;
K o -20; R o -10;
r period -50; r comma -50; v period -40; y period -40; w period -30; f period -30;
quoteright s -30; quoteright A -50;
"""


def make_font(out_path, weight_name, weight_class, w):
    built = build_all(w)
    order = ['.notdef'] + list(built.keys())
    cmap, charstrings, metrics = {}, {}, {}

    nd = T2CharStringPen(500, None)
    for c in ([(50, 0), (450, 0), (450, 700), (50, 700)], [(100, 50), (100, 650), (400, 650), (400, 50)]):
        nd.moveTo(c[0])
        for p in c[1:]:
            nd.lineTo(p)
        nd.closePath()
    charstrings['.notdef'] = nd.getCharString()
    metrics['.notdef'] = (500, 50)

    for name, (uni, g, lsb, rsb, adv) in built.items():
        b = glyph_bounds(g)
        if b is None:
            advance = 230 if name in ('space', 'uni00A0') else 300
            pen = T2CharStringPen(advance, None)
            charstrings[name] = pen.getCharString()
            metrics[name] = (advance, 0)
        else:
            gw = b[2] - b[0]
            if adv:
                advance, shift = adv, (adv - gw) / 2.0 - b[0]
            else:
                advance, shift = round(gw + lsb + rsb), lsb - b[0]
            shifted = Glyph(w, name)
            shifted.extend(g, dx=shift)
            pen = T2CharStringPen(advance, None)
            draw(shifted, pen)
            charstrings[name] = pen.getCharString()
            nb = glyph_bounds(shifted)
            metrics[name] = (int(advance), int(math.floor(nb[0])))
        if uni:
            cmap[uni] = name

    ps = 'SakuraDisplay-' + weight_name
    fb = FontBuilder(UPM, isTTF=False)
    fb.setupGlyphOrder(order)
    fb.setupCharacterMap(cmap)
    fb.setupCFF(ps, {'FullName': 'Sakura Display ' + weight_name, 'FamilyName': 'Sakura Display',
                     'Weight': weight_name}, charstrings, {})
    fb.setupHorizontalMetrics(metrics)
    fb.setupHorizontalHeader(ascent=880, descent=-240)
    fb.setupNameTable({
        'familyName': 'Sakura Display',
        'styleName': weight_name,
        'uniqueFontIdentifier': ps + '-1.0',
        'fullName': 'Sakura Display ' + weight_name,
        'psName': ps,
        'version': 'Version 1.000',
        'copyright': 'Copyright (c) SakuraTV. Original typeface made for the SakuraTV app.',
        'designer': 'SakuraTV',
        'description': 'Display typeface for the SakuraTV app: titles, headers and the wordmark.',
    })
    fb.setupOS2(sTypoAscender=880, sTypoDescender=-240, sTypoLineGap=0, usWinAscent=980, usWinDescent=260,
                sxHeight=X, sCapHeight=H, usWeightClass=weight_class, achVendID='SKRA',
                fsSelection=0x20 if weight_class >= 700 else 0x40)
    fb.setupPost()
    fb.updateHead(macStyle=1 if weight_class >= 700 else 0)
    names = set(order)
    lines = []
    for line in KERN.strip().split(';'):
        parts = line.split()
        if len(parts) == 4 and parts[1] in names and parts[2] in names:
            lines.append(f'  pos {parts[1]} {parts[2]} {parts[3]};')
    fea = 'languagesystem DFLT dflt;\nlanguagesystem latn dflt;\nfeature kern {\n' + '\n'.join(lines) + '\n} kern;\n'
    addOpenTypeFeaturesFromString(fb.font, fea)
    fb.save(out_path)
    print(f'wrote {out_path} ({len(order)} glyphs)')


def specimen(bold, semi, path):
    from PIL import Image, ImageDraw, ImageFont
    W_, H_ = 1600, 1500
    im = Image.new('RGB', (W_, H_), (10, 10, 11))
    d = ImageDraw.Draw(im)
    y = 50
    rows = [
        (bold, 150, 'SakuraTV', (229, 9, 20)),
        (bold, 72, 'Demon Slayer: Kimetsu no Yaiba', (245, 245, 247)),
        (semi, 60, 'Continue Watching  ·  Top 10', (245, 245, 247)),
        (semi, 56, 'Pokémon  Shōnen  Café  Señor  Çà', (161, 161, 170)),
        (bold, 60, 'ABCDEFGHIJKLMNOPQRSTUVWXYZ', (245, 245, 247)),
        (bold, 60, 'abcdefghijklmnopqrstuvwxyz', (245, 245, 247)),
        (bold, 60, '0123456789  ★ 8.2 · 2019 · TV', (245, 245, 247)),
        (semi, 60, '!?.,:;\'"-–&()/#+%  “Hello”', (161, 161, 170)),
        (semi, 64, 'Attack on Titan  JUJUTSU KAISEN', (245, 245, 247)),
        (bold, 64, 'More Like This  Explore', (229, 9, 20)),
    ]
    for font_path, size, text, color in rows:
        f = ImageFont.truetype(font_path, size)
        d.text((60, y), text, font=f, fill=color)
        y += int(size * 1.35)
    im.save(path)
    print(f'wrote {path}')


if __name__ == '__main__':
    ap = argparse.ArgumentParser()
    ap.add_argument('--out', required=True)
    ap.add_argument('--specimen')
    args = ap.parse_args()
    os.makedirs(args.out, exist_ok=True)
    bold = os.path.join(args.out, 'sakura_display_bold.otf')
    semi = os.path.join(args.out, 'sakura_display_semibold.otf')
    make_font(bold, 'Bold', 700, 124)
    make_font(semi, 'SemiBold', 600, 100)
    if args.specimen:
        specimen(bold, semi, args.specimen)
