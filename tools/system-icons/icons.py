"""The system icons drawn for eOr, one function each, on a 600 x 600 canvas. See render.py."""
from shapely.geometry import LineString, Polygon, box
from kit import *
I={}
def icon(f): I[f.__name__.strip('_')]=f; return f
def both(*g): return [*g,*[mirror(x) for x in g]]

@icon
def gamecube():
    # Front view, measured from a photo: two raised figure-eight pods on a body with an arched top.
    s=Icon(); A,B='#8b80d8','#5a4fae'
    s.body(fuse(both(RR(84,72,132,66,30,-13)),2),'#d9dae0','#8b8d97')               # L and R
    s.body(RR(406,84,96,40,18,16),'#5a62d8','#30389c','bodyd')                       # Z
    oct=lambda x,y,r: affinity.rotate(P(*[(x+r*math.cos(math.pi/4*i),y+r*math.sin(math.pi/4*i)) for i in range(8)],r=4),22.5,origin=(x,y))
    for m in(0,1):                                                                   # grips, behind
        q=[i/24 for i in range(25)]                                             # one smooth, tapering curve
        c=[C((1-t)**2*132+2*t*(1-t)*78+t*t*92, (1-t)**2*230+2*t*(1-t)*330+t*t*452, 70-30*t-6*t**4) for t in q]
        h=unary_union([unary_union([a,b]).convex_hull for a,b in zip(c,c[1:])])
        s.body(mirror(h) if m else h,lerp(A,B,.25),dk(B,.12))
    s.body(E(300,238,212,142).intersection(box(80,90,520,286)).buffer(-8).buffer(8),lt(A,.04),dk(B,.1))   # bridge
    pod=fuse([C(158,198,98),C(216,330,63)],50)
    for g in(pod,mirror(pod)): s.body(g,lt(A,.1),B)
    # control stick
    s.shape(C(154,192,69),s.grad(dk(B,.02),lt(A,.22))); s.shape(oct(154,192,52),'#2b2558'); s.shape(oct(154,192,46),s.grad('#8d8f9b','#c5c7d0'))
    s.shape(C(154,190,37),s.grad('#f3f3f6','#a6a8b2'),f='lift')
    for r,c in((28,'#a9abb5'),(19,'#b3b5be'),(10,'#b9bbc4')): s.shape(C(154,190,r),'none',c,2.5)
    s.shape(C(216,330,47),s.grad(dk(B,.02),lt(A,.18))); s.dpad(216,330,33,22,'#bfc1ca')
    # C stick
    s.shape(oct(384,330,46),'#2b2558'); s.shape(oct(384,330,40),s.grad('#d99a08','#ffd23f'))
    s.shape(C(384,328,24),s.grad('#ffe474','#efad10'),f='lift'); s.shape(C(384,328,15),'none','#d9980a',2.5)
    # face buttons: X and Y wrap around A, B sits low on its left
    ax,ay=446,200
    s.shape(C(ax,ay,80),s.grad(dk(B,.02),lt(A,.2)),op=.75)
    bean=lambda a,b: LineString([(ax+61*math.cos(math.radians(t)),ay+61*math.sin(math.radians(t))) for t in range(a,b,2)]).buffer(13)
    s.key(bean(-30,20),'#c6c8d1',w=3.5); s.key(bean(-118,-66),'#c6c8d1',w=3.5)
    s.btn(ax,ay,39,'#12a88c'); s.btn(382,233,21,'#e5323e')
    s.btn(300,206,14,'#c6c8d1')
    return s

def dualshock(s,A,B,f,face,ink,sticks,mid,ring):
    s.body(fuse(both(RR(108,72,108,66,24)),2),lt(A,.05),B,f)
    s.body(fuse([*both(C(160,190,94),cap((140,215),(92,418),80,42)),box(150,110,450,262),C(230,292,54),C(370,292,54)],26),A,B,f)
    for x in(160,440): s.shape(C(x,190,80),s.grad(*face),stroke=ring,sw=2.5)
    for a in range(4):
        g=affinity.rotate(P((148,132),(172,132),(172,160),(160,173),(148,160),r=4),a*90,origin=(160,186)); s.key(g,ink,w=3.5)
    s.ps(440,186,23,42)
    for x in(228,372): s.stick(x,292,36,*sticks)
    mid(s); return s
@icon
def ps2():
    def mid(s):
        s.pill(262,186,26,13,'#77787e'); s.key(P((328,178),(352,186),(328,194),r=2),'#77787e',w=3)
        s.pill(300,226,30,12,'#8a8b91'); s.shape(C(300,204,5),'#ff3b30')
    return dualshock(Icon(),'#5d5e64','#26272b','bodyd',('#55565c','#3a3b40'),'#5c5d63',('#55565c','#141517'),mid,'#2b2c30')
@icon
def ps3():
    def mid(s):
        s.pill(262,176,26,13,'#6f7076'); s.key(P((328,168),(352,176),(328,184),r=2),'#6f7076',w=3)
        s.shape(C(300,232,20),'#0a0a0a',f='small'); s.shape(C(300,232,16),s.grad('#ffffff','#b9bcc6'))
        for i in range(4): s.shape(RR(270+i*16.5,128,10,6,3),'#ff4a3d' if i==0 else '#8d9099')
    return dualshock(Icon(),'#eceef3','#9fa4b0','body',('#e6e8ee','#c3c7d0'),'#4a4b51',('#4d4e54','#7d828e'),mid,'#9aa0ac')
@icon
def ds3():
    s=Icon(); A,B='#3fd3dc','#0b98a8'
    s.body(RR(110,62,380,226,30),A,B); s.shape(RR(128,78,344,190,18),'#15171c'); s.screen(RR(162,96,276,152,4),w=0)
    for x in(145,455): 
        for y in(150,164,178): s.shape(C(x,y,4),'#4b4e57')
    s.shape(RR(140,284,320,22,8),s.grad(dk(B,.35),dk(B,.1)))
    s.body(RR(110,300,380,228,30),A,B); s.shape(RR(196,318,208,150,12),'#15171c'); s.screen(RR(212,332,176,122,4),w=0)
    s.shape(C(153,366,32),s.grad(dk(B,.3),A)); s.shape(C(153,366,25),s.grad('#f3f4f6','#aab0b8'),f='lift'); s.shape(C(153,366,17),s.grad('#b4bac2','#e6e8ec'))
    s.dpad(153,446,24,17,'#d6d8dd')
    for x,y in((447,364),(469,386),(425,386),(447,408)): s.btn(x,y,14,'#d9dbe0')
    for x in(262,300,338): s.pill(x,492,28,11,'#d9dbe0')
    s.btn(447,456,11,'#d9dbe0')
    return s
I['3ds']=I.pop('ds3')
@icon
def switch():
    s=Icon()
    L=fuse([RR(38,150,110,300,54),box(90,150,148,450)],0.1); R=mirror(L)
    s.body(RR(126,150,348,300,10),'#5a5c63','#2c2d32','bodyd'); s.body(L,'#ff7a68','#e8392b'); s.body(R,'#43d3f0','#0aa3d2')
    s.screen(RR(158,178,284,244,5),w=8)
    s.stick(88,226,25,'#4d4e54','#33343a',1.25); s.stick(512,338,25,'#4d4e54','#33343a',1.25)
    for x,y in((0,-25),(25,0),(0,25),(-25,0)): s.btn(88+x,322+y,13,'#4d4e54'); s.btn(512+x,226+y,13,'#4d4e54')
    s.shape(RR(100,172,22,7,3),'#141416'); s.shape(RR(478,172,22,7,3),'#141416'); s.shape(RR(485.5,164.5,7,22,3),'#141416')
    s.shape(RR(98,382,20,20,4),'#2a2b2f'); s.shape(C(494,392,10),'#2a2b2f')
    return s
@icon
def wii():
    s=Icon(); W=('#ffffff','#cfd4dc')
    s.add('<path d="M424 470 C430 560 330 575 300 520 S230 560 190 530" fill="none" stroke="#aeb5c0" stroke-width="12" stroke-linecap="round" filter="url(#small)"/>')
    s.body(RR(128,40,124,500,30),*W)
    s.btn(162,74,9,'#ff6b5e'); s.dpad(190,122,28,20,'#e4e7ec')
    s.key(C(190,194,24),'#e6e9ee'); 
    for x,k in((156,'-'),(190,'h'),(224,'+')):
        s.btn(x,262,12,'#e4e7ec' if k!='h' else '#7fd0f5')
    for i in range(5):
        for j in range(3): s.shape(C(180+j*10,296+i*10,2.6),'#9aa1ad')
    s.btn(190,388,17,'#e4e7ec'); s.btn(190,434,17,'#e4e7ec')
    for i in range(4): s.shape(RR(162+i*15.5,490,9,9,2),'#37a7f0' if i==0 else '#b7bdc8')
    n=fuse([C(410,190,84),cap((410,250),(424,440),72,40)],40); s.body(n,*W)
    s.shape(C(410,176,54),s.grad('#b9c0ca','#eef0f4')); s.shape(C(410,176,37),s.grad('#ffffff','#b3bac5'),f='lift'); s.shape(C(410,176,26),s.grad('#c3c9d2','#f4f5f7'))
    s.shape(RR(392,262,44,9,4),'#b7bdc8')
    return s
@icon
def wiiu():
    s=Icon()
    s.body(fuse([RR(24,150,552,300,64)],1),'#ffffff','#c9ced7'); s.shape(RR(140,166,320,268,16),s.grad('#3a3c42','#17181b')); s.screen(RR(160,196,280,186,4),w=0)
    for x in(84,516): s.shape(C(x,224,37),s.grad('#b4bac5','#eceef2')); s.shape(C(x,224,26),s.grad('#fff','#aab1bc'),f='lift'); s.shape(C(x,224,18),s.grad('#bcc2cc','#f0f1f4'))
    s.dpad(84,320,29,20,'#dfe2e8')
    for x,y in((0,-28),(28,0),(0,28),(-28,0)): s.btn(516+x,320+y,15,'#e4e7ec')
    s.btn(498,390,9,'#e4e7ec'); s.btn(524,396,9,'#e4e7ec'); s.btn(300,409,12,'#37a7f0'); s.shape(C(300,181,4.5),'#6a6d75')
    return s
@icon
def psvita():
    s=Icon()
    s.body(RR(20,168,560,264,130),'#5a5c63','#232428','bodyd'); s.shape(RR(30,178,540,244,120),'none','#8b8e97',2.5,op=.6)
    s.screen(RR(146,196,308,190,4),w=8)
    s.dpad(86,254,27,19,'#55575e'); s.ps(514,254,14,26,'#3c3d42')
    for x in(96,504): s.stick(x,346,22,'#5a5c63','#111215')
    s.btn(172,406,8,'#d5d7dc'); s.btn(412,406,8,'#8a8d95'); s.btn(434,406,8,'#8a8d95')
    return s
def xpad(s,A,B,f,big):
    s.body(fuse(both(RR(112,84,118,58,26,-10)),2),dk(A,.1),dk(B,.12),f)
    w=1.08 if big else 1
    g=fuse([*both(C(168,205,100*w),cap((140,240),(96,420),86*w,48)),box(168,104,432,310),C(212,304,58),C(388,304,58)],40); s.body(g,A,B,f); return s
@icon
def xbox():
    s=xpad(Icon(),'#616369','#26272a','bodyd',1)
    s.shape(C(300,196,64),'#0c0d0e',f='small'); s.shape(C(300,196,55),s.rad('#b8f26a','#2f8f12',.5,.35,.7)); s.shape(E(300,166,34,16),'#fff',op=.4)
    s.stick(150,190,42,'#5b5d64','#141517'); s.dpad(212,310,34,23,'#5b5d64',well='#33353a'); s.stick(388,310,36,'#5b5d64','#141517')
    for x,y,c in((456,234,'#4fc13a'),(498,192,'#ee3b34'),(424,196,'#3a86ee'),(466,154,'#f6bd1a')): s.btn(x,y,22,c)
    s.btn(508,268,12,'#f2f2f4'); s.btn(482,290,12,'#3a3b40')
    s.pill(268,284,22,12,'#7b7d84'); s.pill(332,284,22,12,'#7b7d84')
    return s
@icon
def xbox360():
    s=xpad(Icon(),'#ffffff','#c2c8d1','body',0)
    s.shape(C(300,190,42),'#5d626b',f='small'); s.shape(C(300,190,37),s.grad('#d9dde3','#fbfbfc')); s.shape(C(300,190,30),'none','#e0e4ea',7)
    s.shape(P((300,190),(300,150),(260,150),(260,190)).intersection(C(300,190,33.5).difference(C(300,190,26.5))),'#58d02c'); s.shape(C(300,190,20),s.grad('#f5f6f8','#b3bac5'))
    s.stick(158,186,38,'#8b929e','#a6adb8'); s.dpad(226,300,34,23,'#aeb5c0',well='#cdd2da'); s.stick(374,300,38,'#8b929e','#a6adb8')
    for x,y,c in((444,226,'#4fc13a'),(484,186,'#ee3b34'),(404,186,'#3a86ee'),(444,146,'#f6bd1a')): s.btn(x,y,21,c)
    s.pill(238,190,22,13,'#dfe3e9'); s.pill(356,190,22,13,'#dfe3e9')
    return s
@icon
def steam():
    s=Icon()
    s.body(P((252,376),(348,376),(362,452),(238,452),r=4),'#7d818b','#4a4d55','bodyd'); s.body(RR(188,440,224,30,14),'#8c909a','#565962','bodyd')
    s.body(RR(50,70,500,322,26),'#6b6e77','#33353b','bodyd'); s.screen(RR(76,96,448,264,8),w=5,c='#2a8fe0')
    s.shape(P((76,100),(330,96),(210,360),(76,360)),'#fff',op=.12)
    g=fuse([*both(C(212,372,58),cap((200,390),(166,488),48,26)),box(212,316,388,424)],24); s.body(g,'#ffffff','#bfc5cf')
    s.dpad(208,366,23,16,'#55575e'); s.stick(262,412,20,'#5a5c63','#8b919c'); s.stick(338,412,20,'#5a5c63','#8b919c')
    for x,y,c in((392,386,'#4fc13a'),(412,366,'#ee3b34'),(372,366,'#3a86ee'),(392,346,'#f6bd1a')): s.btn(x,y,12,c)
    s.btn(300,362,13,'#37a7f0')
    return s
@icon
def android():
    s=Icon(); A,B='#7be08f','#2fae5a'
    L=fuse([RR(24,150,132,250,56),cap((78,340),(66,424),52,36)],30); 
    s.body(L,A,B); s.body(mirror(L),A,B)
    s.body(RR(118,158,364,232,30),'#5a5c63','#26272b','bodyd'); s.screen(RR(136,176,328,196,16),w=0); s.shape(C(156,274,7),'#101114')
    s.shape(P((276,228),(276,320),(352,274),r=8),'#fff',op=.95)
    s.stick(70,222,25,'#4d4f56','#1c6b38',1.3); s.dpad(70,312,25,17,'#4d4f56')
    for x,y in((0,-24),(24,0),(0,24),(-24,0)): s.btn(530+x,222+y,13,'#4d4f56')
    s.stick(530,322,25,'#4d4f56','#1c6b38',1.3)
    return s
def keypad(s,x,y,cols,rows,w,h,gx,gy,c,ring='#0a0a0a',lab=None):
    for r in range(rows):
        for q in range(cols):
            X,Y=x+q*(w+gx),y+r*(h+gy); s.key(RR(X,Y,w,h,5),c,ring,2.5)
            if lab: s.text(X+w/2,Y+h*.76,lab[r*cols+q],h*.74,'#24262b' if c[1]>'9' else '#fff')
@icon
def jaguar():
    s=Icon()
    s.body(fuse([RR(60,90,480,190,84),RR(172,150,256,360,44)],36),'#5c5e65','#232428','bodyd')
    s.dpad(150,184,40,27,'#55575e',well='#33353a')
    for x,y in((478,150),(438,186),(398,222)): s.btn(x,y,24,'#e23a34')
    s.pill(272,166,34,14,'#8b8e96'); s.pill(330,166,34,14,'#8b8e96')
    s.shape(RR(204,270,192,216,16),'#111215'); keypad(s,220,284,3,4,46,38,11,12,'#c9ccd3',lab='123456789*0#')
    return s
@icon
def segacd():
    s=Icon()
    s.shape(C(372,196,150),s.grad('#f4f6fa','#a9b1c0'),f='body')
    for i,(a,c) in enumerate((( -70,'#ff9ad0'),(-52,'#ffe08a'),(-34,'#8de8b0'),(-16,'#86c8ff'))):
        w=Polygon([(372,196)]+[(372+160*math.cos(math.radians(a+t)),196+160*math.sin(math.radians(a+t))) for t in range(0,20,3)]); s.shape(w.intersection(C(372,196,145)),c,op=.5)
    s.shape(C(372,196,44),'#fff',op=.7); s.shape(C(372,196,40),'none','#9aa2b1',2.5); s.shape(C(372,196,17),'#6d7482')
    g=fuse([*both(C(166,366,102),cap((150,400),(128,446),88,66)),RR(150,262,300,176,40)],40); s.body(g,'#5c5e65','#232428','bodyd')
    s.shape(C(166,366,72),s.grad('#26272b','#4b4d54')); s.dpad(166,366,44,28,'#5a5c63')
    for x,y in((392,392),(442,362),(490,328)): s.btn(x,y,25,'#55575e')
    s.key(RR(368,300,56,16,8,-24),'#55575e',w=3); s.text(286,352,'CD',44,'#37a7f0')
    return s
@icon
def gx4000():
    s=Icon()
    s.body(RR(46,176,508,240,34),'#666870','#2a2b30','bodyd'); s.shape(RR(64,194,472,204,22),'none','#8d9099',2.5,op=.6)
    s.dpad(158,296,56,36,'#44464c',well='#33353a'); s.shape(C(158,296,8),'#e23a34')
    s.btn(376,316,36,'#e23a34'); s.btn(468,280,36,'#e23a34')
    s.shape(RR(258,222,84,12,6),'#37a7f0'); s.shape(RR(258,240,84,12,6),'#4fc13a'); s.shape(RR(258,258,84,12,6),'#f6bd1a')
    return s
@icon
def arcadia():
    s=Icon()
    s.body(RR(186,40,228,510,38),'#6b6d75','#2c2d32','bodyd'); s.shape(RR(204,58,192,250,22),s.grad('#d9dce2','#a7acb6'))
    s.shape(C(300,176,78),s.grad('#8b909b','#f0f1f4')); s.shape(C(300,176,62),s.grad('#55575e','#26272b'),f='lift'); s.shape(C(300,176,46),s.grad('#2c2d32','#55575e')); s.shape(C(300,176,14),s.grad('#ff8a7d','#e23a34'))
    keypad(s,214,330,3,4,48,34,14,14,'#e6e8ec',lab='123456789C0E')
    for y in(150,204): 
        for x in(182,404): s.shape(RR(x,y,14,36,5),s.grad('#ff8a7d','#e23a34'),f='small')
    return s
@icon
def crvision():
    s=Icon()
    s.body(RR(150,56,300,478,30),'#54565d','#232428','bodyd'); s.shape(RR(150,56,300,478,30).intersection(box(140,196,460,210)),'#f08a24')
    s.stick(236,128,36,'#5a5c63','#141517'); s.btn(372,106,20,'#f08a24'); s.btn(372,154,20,'#f08a24')
    keypad(s,180,234,4,6,48,36,16,10,'#e6e8ec',lab='1234QWERASDFZXCV7890UIOP')
    return s
@icon
def cdi():
    s=Icon()
    s.body(fuse([*both(E(150,300,118,122)),RR(150,206,300,176,40)],40),'#6a6d76','#2b2d33','bodyd')
    s.shape(C(156,300,78),s.grad('#26272b','#565962')); s.shape(C(156,300,62),s.grad('#8fd4ff','#1f83d6'),f='lift'); s.shape(C(156,300,46),s.grad('#1f83d6','#6cc0f5')); s.shape(C(156,300,15),s.grad('#fff','#b9c2cf'))
    s.btn(404,330,30,'#d9dce2'); s.btn(478,290,30,'#d9dce2'); s.btn(424,250,18,'#37a7f0')
    s.shape(C(300,268,33),s.grad('#f4f6fa','#a9b1c0'),f='small'); s.shape(C(300,268,9),'#55585f'); s.shape(RR(272,330,56,8,4),'#8b8e96')
    return s
def keys(s,x,y,w,rows,h,c,gap=5,sp=.52,ring=None):
    for r,n in enumerate(rows):
        k=(w-(n-1)*gap)/n
        for i in range(n): s.shape(RR(x+i*(k+gap),y+r*(h+gap),k,h,4),s.grad(lt(c,.32),c),stroke=ring,sw=1.5)
    Y=y+len(rows)*(h+gap); s.shape(RR(x+w*(1-sp)/2,Y,w*sp,h,4),s.grad(lt(c,.32),c),stroke=ring,sw=1.5)
@icon
def zx81():
    s=Icon()
    s.body(P((92,112),(508,112),(524,500),(76,500),r=22),'#5a5c63','#222327','bodyd'); s.shape(P((100,122),(500,122),(503,212),(97,212),r=8),s.grad('#2d2e33','#44464d'))
    s.text(196,186,'ZX81',52,'#f04a3e'); s.shape(RR(104,246,392,222,10),'#101114')
    for r in range(4):
        for i in range(10):
            x=118+i*37;y=258+r*51; s.shape(RR(x,y,31,40,4),s.grad('#f4f5f7','#c4c9d2')); s.shape(RR(x+5,y+24,21,10,2),'#e0483d' if (r+i)%7==0 else '#33353a')
    return s
@icon
def bbc():
    s=Icon()
    s.body(RR(36,140,528,336,26),'#fbf3e0','#d3c5a3'); 
    for i in range(18): s.shape(RR(72+i*12,166,6,46,3),'#b8a985')
    s.shape(RR(346,164,180,50,8),'#1d1e21'); s.text(436,199,'MICRO',29,'#f0e8d4')
    s.shape(RR(60,236,480,214,12),s.grad('#2d2e33','#17181b'))
    for i in range(10): s.shape(RR(100+i*41,248,36,22,4),s.grad('#ff8a7d','#d8372d'))
    keys(s,76,278,448,[14,13,13,12],25,'#4c4e55'); return s
@icon
def svi():
    s=Icon()
    s.body(RR(36,140,528,320,24),'#ffffff','#c3c8d1'); s.shape(RR(60,162,480,44,8),s.grad('#3a3c42','#1c1d20')); s.text(178,194,'SPECTRA',26,'#e8eaee')
    for i in range(5): s.shape(RR(386+i*28,172,18,24,3),['#e23a34','#f08a24','#f6bd1a','#4fc13a','#37a7f0'][i])
    keys(s,200,232,336,[10,10,10,9],34,'#5b5d64',6)
    s.shape(C(118,332,62),s.grad('#9aa0ab','#eceef2')); s.shape(C(118,332,48),s.grad('#5a5c63','#26272b')); s.shape(C(118,324,32),s.grad('#ff9a8e','#d92f27'),f='lift'); s.shape(E(118,312,18,9),'#fff',op=.4)
    return s
@icon
def apple2():
    s=Icon(); A,B='#fbf1da','#cfbf98'
    s.body(RR(140,44,320,250,24),A,B); s.shape(RR(164,66,232,196,22),s.grad('#33342f','#191a17')); s.shape(RR(178,80,204,168,18),s.grad('#17402a','#0c2417'))
    s.text(210,118,']',34,'#6cf08e'); s.shape(RR(224,94,18,26,2),'#6cf08e'); s.line([(200,150),(300,150)],'#6cf08e',7); s.line([(200,172),(340,172)],'#6cf08e',7,op=.7)
    s.btn(428,92,11,'#8a8069'); s.btn(428,126,11,'#8a8069'); s.shape(C(428,240,6),'#4fc13a')
    s.body(P((112,300),(488,300),(542,540),(58,540),r=20),A,B); s.shape(P((130,372),(470,372),(494,496),(106,496),r=10),'#40382a')
    keys(s,132,382,336,[12,12,11],22,'#7c6b51',5,.6)
    for i,c in enumerate(('#58b947','#f6bd1a','#f08a24','#e23a34','#9a4fb0','#37a7f0')): s.shape(box(132,322+i*4,176,326.4+i*4),c)
    return s
@icon
def fantasy():
    s=Icon(); A,B='#b48cf5','#7446cf'
    s.body(RR(150,40,300,510,44),A,B); s.shape(RR(178,68,244,216,22),'#1d1830'); s.shape(RR(196,86,208,180,6),s.grad('#38305c','#251f42'))
    px=['.XX.XX.','XWXXXXX','XXXXXXX','.XXXXX.','..XXX..','...X...']
    for r,row in enumerate(px):
        for c,v in enumerate(row):
            if v!='.': s.add(f'<rect x="{230+c*20}" y="{117+r*20}" width="20.4" height="20.4" fill="{"#ffd3e2" if v=="W" else "#ff5f8f"}"/>')
    s.dpad(222,376,41,28,'#ffd257'); s.btn(338,402,27,'#ff6f91'); s.btn(398,352,27,'#4fd6d2')
    s.pill(268,482,42,13,'#d9c7ff',-18); s.pill(332,482,42,13,'#d9c7ff',-18)
    return s
@icon
def zmachine():
    s=Icon()
    s.body(P((196,410),(404,410),(440,500),(160,500),r=14),'#e6dfcb','#a89f86'); s.body(RR(60,64,480,368,46),'#fbf5e4','#cfc5a8')
    s.shape(RR(94,94,412,286,40),s.grad('#3a372e','#1c1a15')); s.shape(RR(112,112,376,250,32),s.rad('#4a3208','#1c1203'))
    am='#ffb52e'
    for y,w in((158,250),(186,300),(214,210)): s.line([(146,y),(146+w,y)],am,9)
    s.line([(148,276),(172,296),(148,316)],am,12); s.shape(RR(194,274,28,44,3),am)
    s.shape(P((112,140),(300,112),(200,362),(112,362)),'#fff',op=.05); s.btn(478,406,9,'#4fc13a'); s.shape(RR(100,400,90,8,4),'#a89f86')
    return s
@icon
def j2me():
    s=Icon()
    s.body(RR(196,20,30,90,14),'#5c5e65','#33353b','bodyd'); s.body(fuse([RR(178,60,244,490,64)],1),'#5f8fe8','#2a55b4')
    s.shape(RR(200,92,200,176,20),'#11141c'); s.shape(RR(216,108,168,144,6),s.grad('#c9e88f','#9cc455'))
    for x,y in((0,0),(1,0),(2,0),(2,1),(2,2),(3,2),(4,2)): s.add(f'<rect x="{244+x*20}" y="{140+y*20}" width="17" height="17" fill="#2f4714"/>')
    s.add('<rect x="344" y="220" width="17" height="17" fill="#2f4714"/>')
    s.key(RR(262,284,76,44,20),'#dfe3ea',w=3); s.pill(222,306,34,18,'#4fc13a',b=2.5); s.pill(378,306,34,18,'#e23a34',b=2.5)
    keypad(s,208,350,3,4,54,32,11,12,'#e6e8ec',lab='123456789*0#')
    return s
