"""Generates docs/diagrams/waypoint-{flow,architecture,erd}.drawio.

Usage (from the repo root):
  python3 tools/diagrams.py
  nix run nixpkgs#drawio -- -x -f svg -e -o docs/diagrams/waypoint-erd.drawio.svg docs/diagrams/waypoint-erd.drawio
  (same export for flow and architecture)

The ERD reads the exported Room schema, so rerun this after a schema change. A new
table needs an area in AREA, and a new link needs a verb in LINKS.
"""
import collections
import json
import os
from xml.sax.saxutils import escape as _esc

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'docs', 'diagrams')
SCHEMA = os.path.join(ROOT, 'app', 'schemas', 'com.khoryz666.waypoint.data.AppDatabase', '2.json')

# draw.io's own palette, as in the kefos ERD: (fill, stroke)
BLUE, GREEN, YELLOW = ('#dae8fc', '#6c8ebf'), ('#d5e8d4', '#82b366'), ('#fff2cc', '#d6b656')
PURPLE, ORANGE, GREY = ('#e1d5e7', '#9673a6'), ('#ffe6cc', '#d79b00'), ('#f5f5f5', '#666666')
SLATE, SKY = ('#bac8d3', '#23445d'), ('#b1ddf0', '#10739e')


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

    def box(self, label, x, y, w=160, h=56, color=BLUE, extra='', parent='1'):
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

    def legend(self, items, x, y, w=150):
        for k, (color, label) in enumerate(items):
            dashed = 'dashed=1;' if color is GREY else ''
            self.box(label, x + k * (w + 10), y, w, 24, color, f'fontSize=11;{dashed}')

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
    C = [40 + 200 * k for k in range(6)]  # column x
    R = [90, 230, 340, 450]               # row y
    p.text('<b>Waypoint flow</b>', 40, 10, 400, 30, 16)
    welcome = p.box('Welcome', C[0], R[0], color=YELLOW)
    goal = p.box('Choose a goal', C[1], R[0], color=YELLOW)
    steps = p.box('Make steps', C[2], R[0], color=YELLOW)
    today = p.box('Today\none next step', C[3], R[0], color=BLUE, extra='fontStyle=1;')
    focus = p.box('Focus', C[4], R[0], color=BLUE)
    proof = p.box('Add proof', C[5], R[0], color=BLUE)
    for a, b in [(welcome, goal), (goal, steps), (steps, today), (today, focus), (focus, proof)]:
        p.edge(a, b, ports='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
    p.edge(proof, today, 'done, next step', 'exitX=0.5;exitY=0;entryX=0.5;entryY=0;', [(C[5] + 80, R[0] - 30), (C[3] + 80, R[0] - 30)])

    log = p.box('Log an entry', C[1], R[1], color=PURPLE)
    clear = p.box('Clear?', C[1] + 20, R[2] - 10, 120, 76, PURPLE, 'rhombus;')
    saved = p.box('Saved, with Undo', C[2], R[2], color=PURPLE)
    card = p.box('Confirm card', C[1], R[3], color=PURPLE)
    ai = p.box('AI fill\noptional', C[0], R[3], color=GREY, extra='dashed=1;')
    route = p.box('Route\nedit or split steps', C[3], R[1], color=BLUE)
    coach = p.box('Coach', C[4], R[1], color=GREEN)
    review = p.box('Weekly review', C[4], R[2], color=GREEN)

    mid = R[0] + 56 + 40
    p.edge(today, log, 'Log', 'exitX=0.25;exitY=1;entryX=0.5;entryY=0;', [(C[3] + 40, mid), (C[1] + 80, mid)])
    p.edge(today, route, '', 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;')
    p.edge(today, coach, '', 'exitX=0.75;exitY=1;entryX=0.5;entryY=0;', [(C[3] + 120, mid), (C[4] + 80, mid)])
    p.edge(log, clear, '', 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;')
    p.edge(clear, saved, 'yes', 'exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
    p.edge(clear, card, 'not sure', 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;')
    p.edge(card, saved, 'Save', 'exitX=1;exitY=0.5;entryX=0.5;entryY=1;', [(C[2] + 80, R[3] + 28)])
    p.edge(ai, card, '', 'exitX=1;exitY=0.5;entryX=0;entryY=0.5;', dashed=True)
    p.edge(coach, review, '', 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;')
    p.legend([(YELLOW, 'first run'), (BLUE, 'daily step'), (PURPLE, 'logging'), (GREEN, 'coach'), (GREY, 'optional AI')], 40, 540)
    p.write(os.path.join(OUT, 'waypoint-flow.drawio'))


# ---- architecture -----------------------------------------------------------
def architecture():
    p = Page('waypoint-architecture')
    C = [60 + 190 * k for k in range(5)]
    R = [100, 200, 300, 400, 530]
    p.text('<b>Waypoint architecture</b>', 40, 10, 400, 30, 16)
    p.add(f'<mxCell id="phone" value="Phone" style="rounded=1;arcSize=3;whiteSpace=wrap;html=1;fillColor=none;strokeColor=#666666;verticalAlign=top;align=left;spacingLeft=12;spacingTop=6;fontStyle=1;" parent="1" vertex="1"><mxGeometry x="40" y="50" width="{C[4] + 180}" height="420" as="geometry"/></mxCell>')
    ui = p.box('Compose UI', C[1], R[0], color=BLUE)
    vm = p.box('ViewModels', C[1], R[1], color=BLUE)
    rules = p.box('Rules and parser', C[0], R[1], color=GREEN)
    work = p.box('WorkManager', C[4], R[0], color=YELLOW)
    hub = p.box('Repositories and services', C[1], R[2], C[4] + 160 - C[1], 56, GREEN)
    room = p.box('Room', C[1], R[3], color=PURPLE)
    keys = p.box('Keystore', C[2], R[3], color=PURPLE)
    ds = p.box('DeepSeek client', C[3], R[3], color=ORANGE)
    bk = p.box('Backup client', C[4], R[3], color=ORANGE)
    dso = p.box('DeepSeek\noptional', C[3], R[4], color=GREY, extra='dashed=1;')
    gd = p.box('Google Drive\noptional', C[4], R[4], color=GREY, extra='dashed=1;')
    down = 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;'
    p.edge(ui, vm, '', down)
    p.edge(vm, rules, '', 'exitX=0;exitY=0.5;entryX=1;entryY=0.5;')
    p.edge(vm, hub, '', f'exitX=0.5;exitY=1;entryX={80 / (C[4] + 160 - C[1])};entryY=0;')
    p.edge(work, hub, 'check-in, backup', f'exitX=0.5;exitY=1;entryX={(C[4] + 80 - C[1]) / (C[4] + 160 - C[1])};entryY=0;')
    for t, lab in [(room, ''), (keys, 'secrets'), (ds, ''), (bk, '')]:
        x = {room: C[1], keys: C[2], ds: C[3], bk: C[4]}[t]
        p.edge(hub, t, lab, f'exitX={(x + 80 - C[1]) / (C[4] + 160 - C[1])};exitY=1;entryX=0.5;entryY=0;')
    p.edge(ds, dso, 'message or summary', down, dashed=True)
    p.edge(bk, gd, 'encrypted file', down, dashed=True)
    p.legend([(BLUE, 'screens'), (GREEN, 'logic'), (PURPLE, 'storage'), (ORANGE, 'network clients'), (GREY, 'optional, off the phone')], 40, 620)
    p.write(os.path.join(OUT, 'waypoint-architecture.drawio'))


# ---- ERD --------------------------------------------------------------------
AREA = dict(
    goals=('tracks units proofs next_steps commits', BLUE),
    log=('logs sessions feedback', PURPLE),
    review=('reviews review_questions coach_messages private_notes', ORANGE),
    days=('day_types day_assignments', YELLOW),
    life=('sleep_records balance_events', SKY),
    system=('usage_records', SLATE),
)
# (child, column) -> (parent, verb read from the parent side). Room declares only the
# first two as foreign keys; the rest are ID columns linked by convention (dashed).
LINKS = {
    ('units', 'trackId'): ('tracks', 'has'),
    ('proofs', 'stepId'): ('units', 'is proven by'),
    ('tracks', 'predecessorId'): ('tracks', 'continues as'),
    ('sessions', 'trackId'): ('tracks', 'is timed in'),
    ('next_steps', 'trackId'): ('tracks', 'suggests'),
    ('logs', 'trackId'): ('tracks', 'keeps'),
    ('logs', 'sessionId'): ('sessions', 'is logged as'),
    ('commits', 'trackId'): ('tracks', 'has'),
    ('commits', 'logId'): ('logs', 'records'),
    ('proofs', 'logId'): ('logs', 'attaches'),
    ('feedback', 'logId'): ('logs', 'gets'),
    ('feedback', 'reviewId'): ('reviews', 'gets'),
    ('feedback', 'trackId'): ('tracks', 'gets'),
    ('day_assignments', 'dayTypeId'): ('day_types', 'is assigned as'),
}
KEY_Y, DATA_G, LINK_P, MONEY_O = '#fff2cc', '#d5e8d4', '#e1d5e7', '#ffe6cc'


def erd():
    db = json.load(open(SCHEMA))['database']
    cols, pk, room_fk, uniq = {}, {}, set(), collections.defaultdict(list)
    for e in db['entities']:
        t = e['tableName']
        cols[t] = [(f['columnName'], f['notNull']) for f in e['fields']]
        pk[t] = e['primaryKey']['columnNames']
        for f in e.get('foreignKeys', []):
            room_fk.add((t, f['columns'][0]))
            assert (t, f['columns'][0]) in LINKS, (t, f)
        for i in e.get('indices', []):
            if i['unique']:
                uniq[t].append(i['columnNames'])
    area = {t: a for a, (ts, _) in AREA.items() for t in ts.split()}
    assert set(area) == set(cols), set(area) ^ set(cols)
    rel = [(ch, c, par, verb) for (ch, c), (par, verb) in LINKS.items()]
    for ch, c, _, _ in rel:
        assert c in dict(cols[ch]), (ch, c)

    p = Page('waypoint-erd')
    p.text('<b>Waypoint database</b><br><font style="font-size: 11px;">Room schema v2. Solid lines are Room foreign keys. Dashed lines are ID columns linked by convention.</font>', 40, 0, 900, 50, 16)
    p.legend([(YELLOW, 'primary key'), (GREEN, 'data'), (PURPLE, 'link or status'), (ORANGE, 'money'), (('#ffffff', '#999999'), 'time')], 40, 54)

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
        f, s = AREA[area[t]][1]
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
            if c in pk[t]:
                fill = KEY_Y
            elif c in fkc or c in ('status', 'kind', 'parseStatus', 'role', 'period'):
                fill = LINK_P
            elif c in ('amount', 'costCny'):
                fill = MONEY_O
            elif c.endswith('At') or c in ('date', 'start', 'end'):
                fill = 'none'
            else:
                fill = DATA_G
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


if __name__ == '__main__':
    flow()
    architecture()
    erd()
    print('wrote', ', '.join(f'waypoint-{n}.drawio' for n in ('flow', 'architecture', 'erd')))
