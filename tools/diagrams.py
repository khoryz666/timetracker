"""Generates site/diagrams/waypoint-{flow,architecture,erd}.drawio.

Usage (from the repo root):
  python3 tools/diagrams.py
  nix run nixpkgs#drawio -- -x -f svg -e -b 10 -o site/diagrams/waypoint-erd.drawio.svg site/diagrams/waypoint-erd.drawio
  (same export for flow and architecture)
  python3 tools/diagrams.py white    gives the exports a white page, for GitHub's dark mode

The ERD reads the tables in src/app/Db.kt, so rerun this after a schema change.
"""
import collections
import os
import re
import sys
from xml.sax.saxutils import escape as _esc

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'site', 'diagrams')
SCHEMA = os.path.join(ROOT, 'src', 'app', 'Db.kt')

# Plain black on white; dashed marks what is optional and off the phone.
PLAIN = ('#ffffff', '#000000')
GREY = ('#ffffff', '#666666')


def esc(s):
    return _esc(str(s), {'"': '&quot;', '\n': '&#10;'})


class Page:
    def __init__(self, name):
        self.name, self.cells, self.n = name, [], 0

    def nid(self, p):
        self.n += 1
        return f'{p}{self.n}'

    def add(self, xml):
        self.cells.append(xml)

    def box(self, label, x, y, w=160, h=56, color=PLAIN, extra='', parent='1'):
        i = self.nid('b')
        f, s = color
        self.add(f'<mxCell id="{i}" value="{esc(label)}" style="rounded=1;arcSize=12;whiteSpace=wrap;html=1;fillColor={f};strokeColor={s};{extra}" parent="{parent}" vertex="1"><mxGeometry x="{x}" y="{y}" width="{w}" height="{h}" as="geometry"/></mxCell>')
        return i

    def text(self, html, x, y, w, h, size=12, align='left'):
        self.add(f'<mxCell id="{self.nid("t")}" value="{esc(html)}" style="text;html=1;align={align};verticalAlign=top;fontSize={size};" parent="1" vertex="1"><mxGeometry x="{x}" y="{y}" width="{w}" height="{h}" as="geometry"/></mxCell>')

    def edge(self, a, b, label='', ports='', pts=(), extra='endArrow=block;endFill=1;', dashed=False):
        i = self.nid('e')
        p = ''.join(f'<mxPoint x="{x}" y="{y}"/>' for x, y in pts)
        geo = f'<mxGeometry relative="1" as="geometry"><Array as="points">{p}</Array></mxGeometry>' if pts else '<mxGeometry relative="1" as="geometry"/>'
        self.add(f'<mxCell id="{i}" value="{esc(label)}" style="edgeStyle=orthogonalEdgeStyle;rounded=0;html=1;{ports}{extra}{"dashed=1;" if dashed else ""}labelBackgroundColor=#ffffff;" parent="1" source="{a}" target="{b}" edge="1">{geo}</mxCell>')
        return i

    def write(self, path):
        body = '\n        '.join(self.cells)
        xml = (f'<mxfile host="tools/diagrams.py">\n  <diagram name="{esc(self.name)}" id="{esc(self.name)}">\n'
               f'    <mxGraphModel grid="0" gridSize="10" guides="1" tooltips="1" connect="1" arrows="1" fold="1" page="0" pageScale="1" math="0" shadow="0" background="#ffffff">\n'
               f'      <root>\n        <mxCell id="0"/>\n        <mxCell id="1" parent="0"/>\n        {body}\n      </root>\n    </mxGraphModel>\n  </diagram>\n</mxfile>\n')
        with open(path, 'w') as f:
            f.write(xml)


# ---- flow -------------------------------------------------------------------
def flow():
    p = Page('waypoint-flow')
    C = [40 + 210 * k for k in range(6)]  # column x
    R = [90, 230, 340, 450]               # row y
    side = 'exitX=1;exitY=0.5;entryX=0;entryY=0.5;'
    down = 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;'
    p.text('<b>Waypoint flow</b>', 40, 10, 400, 30, 16)

    # one day, left to right
    wake = p.box('Wake up\nthe day begins', C[0], R[0])
    night = p.box('Night right?', C[1] + 20, R[0] - 10, 120, 76, extra='rhombus;')
    today = p.box('Today\nthree buttons', C[2], R[0], extra='fontStyle=1;')
    run = p.box('Work, Self or Sleep\none runs', C[3], R[0])
    sleep = p.box('Sleep\nthe day ends', C[5], R[0])
    p.edge(wake, night, '', side)
    p.edge(night, today, 'yes', side)
    p.edge(today, run, 'tap', side)
    p.edge(run, sleep, 'bedtime, also after midnight', side)
    p.edge(sleep, wake, 'next waking up', 'exitX=0.5;exitY=0;entryX=0.5;entryY=0;', [(C[5] + 80, R[0] - 40), (C[0] + 80, R[0] - 40)])

    # fixing and looking back
    fix = p.box('Fix a block\ndrag, change, split', C[1], R[1])
    undo = p.box('Saved, with Undo', C[1], R[2])
    past = p.box('Past\nweek, month, year', C[2], R[1])
    day = p.box('One day', C[2], R[2])
    drive = p.box('Google Drive\noptional, every night', C[1], R[3], color=GREY, extra='dashed=1;')
    p.edge(night, fix, 'fix', down)
    p.edge(fix, undo, '', down)
    p.edge(today, past, '', down)
    p.edge(past, day, '', down)
    p.edge(day, fix, '', 'exitX=0;exitY=0.5;entryX=1;entryY=0.5;', [(C[2] - 25, R[2] + 28), (C[2] - 25, R[1] + 28)])
    p.edge(undo, drive, 'whole history', down, dashed=True)

    # the nudge
    scroll = p.box('Scrolling\ncounted by itself', C[3], R[1])
    nudge = p.box('Nudge\nat 10 and 30 min', C[3], R[2])
    late = p.box('Near bedtime?', C[4] + 10, R[2] - 12, 140, 80, extra='rhombus;')
    ten = p.box('Work 10 min\nthen stay or stop', C[4], R[1])
    quiet = p.box('Quiet for 2 hours', C[3], R[3])
    p.edge(run, scroll, '', down)
    p.edge(scroll, nudge, '', down)
    p.edge(nudge, late, '', side)
    p.edge(late, ten, 'no', 'exitX=0.5;exitY=0;entryX=0.5;entryY=1;')
    p.edge(late, sleep, 'yes, sleep', 'exitX=1;exitY=0.5;entryX=0.5;entryY=1;', [(C[5] + 80, R[2] + 28)])
    p.edge(nudge, quiet, 'ignored twice', down)
    p.edge(ten, run, '', 'exitX=0.5;exitY=0;entryX=0.75;entryY=1;', [(C[4] + 80, R[1] - 34), (C[3] + 120, R[1] - 34)])
    p.write(os.path.join(OUT, 'waypoint-flow.drawio'))


# ---- architecture -----------------------------------------------------------
def architecture():
    p = Page('waypoint-architecture')
    C = [60 + 190 * k for k in range(5)]
    R = [110, 230, 370, 460]
    wide = C[4] + 160 - C[0]
    down = 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;'
    both = 'startArrow=block;startFill=1;endArrow=block;endFill=1;'

    def frame(i, label, x, y, w, h, align='left'):
        p.add(f'<mxCell id="{i}" value="{label}" style="rounded=1;arcSize=3;whiteSpace=wrap;html=1;fillColor=none;strokeColor=#000000;verticalAlign=top;align={align};spacingLeft=12;spacingRight=12;spacingTop=6;fontStyle=1;" parent="1" vertex="1"><mxGeometry x="{x}" y="{y}" width="{w}" height="{h}" as="geometry"/></mxCell>')

    def at(k):
        return (C[k] + 80 - C[0]) / wide

    p.text('<b>Waypoint architecture</b>', 40, 10, 400, 30, 16)
    frame('app', 'src/app, Android only', 40, 50, wide + 40, 260)
    frame('core', 'src/core, plain Kotlin, tested without a phone', 40, 330, wide + 40, 200, 'right')
    view = p.box('SceneView\ndraws and takes touch', C[0], R[0])
    notes = p.box('Notes\nnotifications', C[1], R[0])
    wid = p.box('Widgets and tile', C[2], R[0])
    beat = p.box('Beat\nservice, every 30 s', C[3], R[0])
    drive = p.box('Drive\nnightly job', C[4], R[0])
    hub = p.box('Hub\nthe one shared state', C[0], R[1], wide, 56, extra='fontStyle=1;')
    for k, b in enumerate((view, notes, wid, beat, drive)):
        p.edge(b, hub, '', f'exitX=0.5;exitY=1;entryX={at(k)};entryY=0;', extra=both)

    screens = p.box('Screens\nnodes to draw', C[0], R[2])
    app = p.box('App\nevery action', C[1], R[2], 350, 56, extra='fontStyle=1;')
    rules = p.box('Notices and Night\nwhen to speak', C[3], R[2])
    stats = p.box('Stats\npast effort', C[4], R[2])
    days = p.box('Days and Log\na day is waking up to waking up', C[0], R[3], wide, 48)
    p.edge(hub, screens, '', f'exitX={at(0)};exitY=1;entryX=0.5;entryY=0;', extra=both)
    p.edge(hub, app, 'actions, state', f'exitX={(C[1] + 175 - C[0]) / wide};exitY=1;entryX=0.5;entryY=0;', extra=both)
    for k, b in ((0, screens), (3, rules), (4, stats)):
        p.edge(b, days, '', f'exitX=0.5;exitY=1;entryX={at(k)};entryY=0;')
    p.edge(app, days, '', f'exitX=0.5;exitY=1;entryX={(C[1] + 175 - C[0]) / wide};entryY=0;')

    X = C[4] + 260
    sql = p.box('SQLite\nfive tables', X, R[1])
    usage = p.box('Usage access\nwhich app, and when', X, 0)
    gd = p.box('Google Drive\noptional, whole history', X, R[0], color=GREY, extra='dashed=1;')
    p.edge(hub, sql, '', 'exitX=1;exitY=0.5;entryX=0;entryY=0.5;', extra=both)
    p.edge(usage, beat, '', 'exitX=0;exitY=0.5;entryX=0.5;entryY=0;', [(C[3] + 80, 28)])
    p.edge(drive, gd, '', 'exitX=1;exitY=0.5;entryX=0;entryY=0.5;', dashed=True)
    p.write(os.path.join(OUT, 'waypoint-architecture.drawio'))


# ---- ERD --------------------------------------------------------------------
# (child, column) -> (parent, verb read from the parent side).
LINKS = {
    ('session', 'label_id'): ('label', 'names'),
    ('scroll', 'app_id'): ('app', 'was open in'),
}


def erd():
    cols, pk, room_fk, uniq = {}, {}, set(), collections.defaultdict(list)
    sql = re.search(r'SCHEMA = """(.*?)"""', open(SCHEMA).read(), re.S)[1]
    for t, body in re.findall(r'CREATE TABLE (\w+) \((.*?)\n\);', sql, re.S):
        cols[t], pk[t] = [], []
        for line in body.strip().splitlines():
            line = line.strip().rstrip(',')
            if line.startswith('UNIQUE'):
                uniq[t].append(re.search(r'\((.*)\)', line)[1].split(', '))
                continue
            c = line.split()[0]
            cols[t].append((c, 'NOT NULL' in line))
            if 'PRIMARY KEY' in line:
                pk[t].append(c)
            ref = re.search(r'REFERENCES (\w+)', line)
            if ref:
                room_fk.add((t, c))
                assert LINKS[t, c][0] == ref[1], (t, c)
    rel = [(ch, c, par, verb) for (ch, c), (par, verb) in LINKS.items()]
    for ch, c, _, _ in rel:
        assert c in dict(cols[ch]), (ch, c)

    p = Page('waypoint-erd')
    p.text('<b>Waypoint database</b><br><font style="font-size: 11px;">Times are milliseconds since 1970. A session without end_at is running. Scrolling lies on top of sessions.</font>', 40, 0, 900, 50, 16)

    # columns: parents left of children; tables with no links go last
    linked = {t for ch, _, par, _ in rel for t in (ch, par)}
    depth = {t: 0 for t in linked}
    for _ in linked:
        for ch, _, par, _ in rel:
            if par != ch and depth[ch] < depth[par] + 1:
                depth[ch] = depth[par] + 1
    alone = sorted(t for t in cols if t not in linked)
    colmap = collections.defaultdict(list)
    for t in linked:
        colmap[depth[t]].append(t)
    slot = {}
    for d in sorted(colmap):
        def bary(t):
            ps = [slot[par] for ch, _, par, _ in rel if ch == t and par in slot]
            return (sum(ps) / len(ps) if ps else 99, t)
        if d == 0:  # roots: the most-linked table first
            colmap[d].sort(key=lambda t: (-sum(par == t for _, _, par, _ in rel), t))
        else:
            colmap[d].sort(key=bary)
        for i, t in enumerate(colmap[d]):
            slot[t] = i
    base = max(colmap) + 1
    for i, t in enumerate(alone):  # two per column
        colmap[base + i // 2].append(t)
        depth[t] = base + i // 2

    RH, LANE, LABEL_W = 26, 14, 110

    def skips(ch, par):
        return depth[ch] - depth[par] > 1

    links = [r for r in rel if r[0] != r[2]]
    lanes = collections.Counter(depth[ch] for ch, _, _, _ in links)
    lanes.update(depth[par] + 1 for ch, _, par, _ in links if skips(ch, par))
    ncorr = sum(1 for ch, _, par, _ in links if skips(ch, par))
    top = 120 + 12 * ncorr
    T, x, gap_start = {}, 40, {}

    def table(t, x, y):
        f, s = PLAIN
        fkc = {c for ch, c, _, _ in rel if ch == t}
        w = max(190, 60 + 8 * max(len(c) for c, _ in cols[t] + [(t, 0)]))
        h = RH * (len(cols[t]) + 1)
        tid = p.nid('t')
        p.add(f'<mxCell id="{tid}" value="{t}" style="shape=table;startSize={RH};container=1;collapsible=0;childLayout=tableLayout;fixedRows=1;rowLines=0;fontStyle=1;align=center;resizeLast=1;html=1;fillColor={f};strokeColor={s};" parent="1" vertex="1"><mxGeometry x="{x}" y="{y}" width="{w}" height="{h}" as="geometry"/></mxCell>')
        rows, n = {}, 0
        for i, (c, notnull) in enumerate(cols[t]):
            k = ['PK'] if c in pk[t] else []
            if c in fkc:
                n += 1
                k.append(f'FK{n}')
            fill = 'none'
            r = p.nid('r')
            rows[c] = r
            last = i == len(pk[t]) - 1
            p.add(f'<mxCell id="{r}" value="" style="shape=tableRow;horizontal=0;startSize=0;swimlaneHead=0;swimlaneBody=0;fillColor=none;collapsible=0;dropTarget=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;top=0;left=0;right=0;bottom={1 if last else 0};" parent="{tid}" vertex="1"><mxGeometry y="{RH * (i + 1)}" width="{w}" height="{RH}" as="geometry"/></mxCell>')
            p.add(f'<mxCell id="{p.nid("k")}" value="{",".join(k)}" style="shape=partialRectangle;connectable=0;fillColor=none;top=0;left=0;bottom=0;right=0;fontStyle=1;fontSize=11;overflow=hidden;html=1;" parent="{r}" vertex="1"><mxGeometry width="52" height="{RH}" as="geometry"><mxRectangle width="52" height="{RH}" as="alternateBounds"/></mxGeometry></mxCell>')
            p.add(f'<mxCell id="{p.nid("c")}" value="{c}{"" if notnull or c in pk[t] else "?"}" style="shape=partialRectangle;connectable=0;fillColor={fill};top=0;left=0;bottom=0;right=0;align=left;spacingLeft=6;fontSize=11;fontStyle={5 if c in pk[t] else 0};overflow=hidden;html=1;" parent="{r}" vertex="1"><mxGeometry x="52" width="{w - 52}" height="{RH}" as="geometry"><mxRectangle width="{w - 52}" height="{RH}" as="alternateBounds"/></mxGeometry></mxCell>')
        return dict(id=tid, rows=rows, x=x, y=y, w=w, h=h, t=t)

    for d in sorted(colmap):
        gap_start[d] = x
        x += (30 + LANE * lanes[d] + LABEL_W) if lanes[d] else 0
        y, wmax = top, 0
        for t in colmap[d]:
            T[t] = table(t, x, y)
            y += T[t]['h'] + 40
            wmax = max(wmax, T[t]['w'])
        x += wmax + 50

    def row_y(Tt, c):
        return Tt['y'] + RH * ([n for n, _ in cols[Tt['t']]].index(c) + 1) + RH / 2

    used = collections.Counter()
    for ch, c, par, verb in sorted(rel, key=lambda r: (depth[r[0]], row_y(T[r[2]], pk[r[2]][0]))):
        P, Cc = T[par], T[ch]
        notnull = dict(cols[ch])[c]
        one = any(u == [c] for u in uniq[ch])
        start = 'ERmandOne' if notnull else 'ERzeroToOne'
        end = 'ERzeroToOne' if one else 'ERzeroToMany'
        style = f'endArrow={end};endFill=0;startArrow={start};startFill=0;'
        dashed = (ch, c) not in room_fk
        sy, dy = row_y(P, pk[par][0]), row_y(Cc, c)
        if P is Cc:
            lx = P['x'] + P['w'] + 24
            e = p.edge(P['rows'][pk[par][0]], Cc['rows'][c], '', 'exitX=1;exitY=0.5;entryX=1;entryY=0.5;', [(lx, sy), (lx, dy)], style, dashed)
            p.add(f'<mxCell id="{p.nid("l")}" value="{esc(verb)}" style="edgeLabel;html=1;align=left;resizable=0;points=[];labelBackgroundColor=#ffffff;" parent="{e}" vertex="1" connectable="0"><mxGeometry x="1" relative="1" as="geometry"><mxPoint x="20" y="-12" as="offset"/></mxGeometry></mxCell>')
            continue
        d = depth[ch]
        lx = gap_start[d] + 16 + LANE * used[d]
        used[d] += 1
        pts = [(lx, sy), (lx, dy)]
        if skips(ch, par):  # up into a corridor above the tables, across, then down
            g = depth[par] + 1
            l1 = gap_start[g] + 16 + LANE * used[g]
            used[g] += 1
            cy = top - 16 - 12 * used['corridor']
            used['corridor'] += 1
            pts = [(l1, sy), (l1, cy), (lx, cy), (lx, dy)]
        e = p.edge(P['rows'][pk[par][0]], Cc['rows'][c], '', 'exitX=1;exitY=0.5;entryX=0;entryY=0.5;', pts, style, dashed)
        p.add(f'<mxCell id="{p.nid("l")}" value="{esc(verb)}" style="edgeLabel;html=1;align=right;verticalAlign=bottom;resizable=0;points=[];labelBackgroundColor=none;fontSize=11;" parent="{e}" vertex="1" connectable="0"><mxGeometry x="1" relative="1" as="geometry"><mxPoint x="-14" y="-1" as="offset"/></mxGeometry></mxCell>')
    p.write(os.path.join(OUT, 'waypoint-erd.drawio'))


def white():
    for n in ('flow', 'architecture', 'erd'):
        path = os.path.join(OUT, f'waypoint-{n}.drawio.svg')
        svg = open(path).read()
        svg = re.sub(r'(<svg [^>]*?style=")[^"]*"', r'\1background: #ffffff; color-scheme: light;"', svg, count=1)
        open(path, 'w').write(svg)


if __name__ == '__main__':
    if sys.argv[1:] == ['white']:
        white()
        sys.exit()
    os.makedirs(OUT, exist_ok=True)
    flow()
    architecture()
    erd()
    print('wrote', ', '.join(f'waypoint-{n}.drawio' for n in ('flow', 'architecture', 'erd')))
