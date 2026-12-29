"""Shapes and shading for the system icons: soft plastic bodies, outlined buttons, sticks and screens."""
import math
from shapely.geometry import Point, Polygon, LineString, box
from shapely.ops import unary_union
from shapely import affinity
def lerp(a,b,t):
    a=a.lstrip('#');b=b.lstrip('#')
    return '#'+''.join('%02x'%round(int(a[i:i+2],16)*(1-t)+int(b[i:i+2],16)*t) for i in(0,2,4))
lt=lambda c,t=.3:lerp(c,'#ffffff',t)
dk=lambda c,t=.3:lerp(c,'#000000',t)
def C(x,y,r): return Point(x,y).buffer(r,64)
def E(x,y,a,b,rot=0): return affinity.rotate(affinity.scale(Point(x,y).buffer(1,64),a,b),rot,origin=(x,y))
def RR(x,y,w,h,r,rot=0):
    r=min(r,w/2-.01,h/2-.01); g=box(x+r,y+r,x+w-r,y+h-r).buffer(r,32)
    return affinity.rotate(g,rot,origin='center')
def P(*p,r=0): 
    g=Polygon(p); return g.buffer(-r).buffer(r,32) if r else g
def cap(p,q,r1,r2): return unary_union([C(*p,r1),C(*q,r2)]).convex_hull   # tapered capsule
def fuse(shapes,r=20,out=0):
    g=unary_union(shapes).buffer(r,32).buffer(-r,32)
    return g.buffer(-out,32).buffer(out,32) if out else g
def mirror(g,cx=300): return affinity.scale(g,-1,1,origin=(cx,0))
def d(g):
    gs=g.geoms if hasattr(g,'geoms') else [g]; o=''
    for q in gs:
        for ring in [q.exterior,*q.interiors]: o+='M'+' '.join(f'{x:.1f},{y:.1f}' for x,y in ring.coords[:-1])+'Z'
    return o
class Icon:
    def __init__(s): s.defs=[];s.o=[];s.n=0
    def grad(s,c1,c2,y1=0,y2=1,x1=0,x2=0,units='objectBoundingBox'):
        s.n+=1; s.defs.append(f'<linearGradient id="g{s.n}" x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}" gradientUnits="{units}"><stop stop-color="{c1}"/><stop offset="1" stop-color="{c2}"/></linearGradient>'); return f'url(#g{s.n})'
    def rad(s,c1,c2,cx=.5,cy=.4,r=.6):
        s.n+=1; s.defs.append(f'<radialGradient id="g{s.n}" cx="{cx}" cy="{cy}" r="{r}"><stop stop-color="{c1}"/><stop offset="1" stop-color="{c2}"/></radialGradient>'); return f'url(#g{s.n})'
    def add(s,x): s.o.append(x); return s
    def shape(s,g,fill,stroke=None,sw=3,op=1,f=None):
        s.add(f'<path d="{d(g)}" fill="{fill}" fill-rule="evenodd"'+(f' stroke="{stroke}" stroke-width="{sw}" stroke-linejoin="round"' if stroke else '')+(f' opacity="{op}"' if op!=1 else '')+(f' filter="url(#{f})"' if f else '')+'/>'); return s
    def body(s,g,c1,c2,f='body'): return s.shape(g,s.grad(c1,c2),f=f)
    def panel(s,g,c1,c2,line=None,sw=3): return s.shape(g,s.grad(c1,c2),stroke=line,sw=sw)
    def btn(s,x,y,r,c,ring='#0a0a0a'):
        s.shape(C(x,y,r),ring,f='small'); s.shape(C(x,y,r*.82),s.grad(lt(c,.45),c)); s.shape(E(x,y-r*.36,r*.5,r*.26),'#fff',op=.35); return s
    def key(s,g,c,ring='#0a0a0a',w=4):   # any-shape button
        s.shape(g.buffer(w),ring,f='small'); s.shape(g,s.grad(lt(c,.38),c)); return s
    def pill(s,x,y,w,h,c,rot=0,ring='#0a0a0a',b=3.5): return s.key(RR(x-w/2,y-h/2,w,h,99,rot),c,ring,b)
    def dpad(s,x,y,L,W,c='#55565a',well=None):
        if well: s.shape(C(x,y,L*1.32),s.grad(dk(well,.22),lt(well,.12)))
        g=fuse([RR(x-L,y-W/2,2*L,W,5),RR(x-W/2,y-L,W,2*L,5)],2); s.key(g,c,w=4)
        return s.shape(C(x,y,W*.3),dk(c,.25))
    def stick(s,x,y,r,c='#4a4b50',well='#17181b',wr=1.35):
        s.shape(C(x,y,r*wr),s.grad(dk(well,.5),lt(well,.16))); s.shape(C(x,y,r),s.grad(lt(c,.35),dk(c,.35)),f='lift')
        s.shape(C(x,y,r*.7),s.grad(dk(c,.28),lt(c,.18))); return s
    def screen(s,g,frame='#0b0c0f',w=9,c='#33ade9'):
        if w: s.shape(g.buffer(w,32),frame)
        return s.shape(g,s.grad(lt(c,.08),dk(c,.04)))
    def line(s,pts,c,w,cap='round',op=1): return s.add('<polyline points="'+' '.join(f'{x},{y}' for x,y in pts)+f'" fill="none" stroke="{c}" stroke-width="{w}" stroke-linecap="{cap}" stroke-linejoin="round" opacity="{op}"/>')
    def text(s,x,y,t,size,c,extra=''): return s.add(f'<text x="{x}" y="{y}" font-family="Nunito,Avenir Next,Helvetica" font-weight="800" font-size="{size}" fill="{c}" text-anchor="middle" {extra}>{t}</text>')
    def ps(s,x,y,r,gap,c='#3c3d42'):
        for (dx,dy,col,k) in [(0,-1,'#4fd08a','t'),(1,0,'#ff8078','o'),(0,1,'#6cc0f5','x'),(-1,0,'#f0a0d0','s')]:
            X,Y=x+dx*gap,y+dy*gap; s.btn(X,Y,r,c); q=r*.48
            if k=='t': s.shape(P((X,Y-q*1.05),(X+q,Y+q*.75),(X-q,Y+q*.75)),'none',col,3.4)
            if k=='o': s.shape(C(X,Y,q),'none',col,3.4)
            if k=='s': s.shape(box(X-q*.88,Y-q*.88,X+q*.88,Y+q*.88),'none',col,3.4)
            if k=='x': s.line([(X-q*.9,Y-q*.9),(X+q*.9,Y+q*.9)],col,3.6); s.line([(X+q*.9,Y-q*.9),(X-q*.9,Y+q*.9)],col,3.6)
        return s
    def svg(s):
        # body = soft plastic: light inner edge on top, dark inner edge below, drop shadow
        def flt(i,dy,b,o,hi=.55,lo=.4,ib=5,io=5): return f'''<filter id="{i}" x="-20%" y="-20%" width="140%" height="150%" color-interpolation-filters="sRGB">
<feGaussianBlur in="SourceAlpha" stdDeviation="{b}" result="b"/><feOffset in="b" dy="{dy}" result="bo"/><feComponentTransfer in="bo" result="sh"><feFuncR type="linear" slope="0"/><feFuncG type="linear" slope="0"/><feFuncB type="linear" slope="0"/><feFuncA type="linear" slope="{o}"/></feComponentTransfer>
<feGaussianBlur in="SourceAlpha" stdDeviation="{ib}" result="ib"/>
<feOffset in="ib" dx="{io*.4}" dy="{io}" result="d1"/><feComposite in="SourceAlpha" in2="d1" operator="out" result="e1"/><feFlood flood-color="#fff" flood-opacity="{hi}"/><feComposite in2="e1" operator="in" result="hi"/>
<feOffset in="ib" dx="{-io*.4}" dy="{-io}" result="d2"/><feComposite in="SourceAlpha" in2="d2" operator="out" result="e2"/><feFlood flood-color="#000" flood-opacity="{lo}"/><feComposite in2="e2" operator="in" result="lo"/>
<feMerge><feMergeNode in="sh"/><feMergeNode in="SourceGraphic"/><feMergeNode in="lo"/><feMergeNode in="hi"/></feMerge></filter>'''
        f=flt('body',7,7,.5)+flt('bodyd',7,7,.5,hi=.38,lo=.45)+flt('part',3,3,.4,ib=2.5,io=2.5)
        f+='<filter id="small" x="-30%" y="-30%" width="160%" height="170%"><feDropShadow dx="0" dy="3" stdDeviation="2.5" flood-opacity=".35"/></filter><filter id="lift" x="-40%" y="-40%" width="180%" height="200%"><feDropShadow dx="0" dy="6" stdDeviation="5" flood-opacity=".6"/></filter><filter id="glow" x="-100%" y="-100%" width="300%" height="300%"><feGaussianBlur stdDeviation="7"/></filter>'
        return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 600 600">'+'<defs>'+f+''.join(s.defs)+'</defs>'+''.join(s.o)+'</svg>'
