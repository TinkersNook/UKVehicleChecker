"""Draws the app icon layers with Pillow. Run from the project folder:  python tools/make_icon.py
Writes the background, foreground and single-colour layers into app/src/main/res/drawable-nodpi/.
The shapes are plain coordinates, so the artwork can be edited and redrawn from this file."""
from PIL import Image, ImageDraw
import math
N=108
BG_TOP,BG_BOT=(34,176,168),(12,98,98)
CAR='#FFFFFF'; SHADE='#D6E3E7'; GLASS='#16323F'; TYRE='#10262C'; LIGHT='#FFE08A'
ROAD='#1B3B40'; DASH='#FFFFFF'; AMBER='#F5B700'
def sample_path(cmds,n=14):
    out=[];cur=None
    for c in cmds:
        if c[0] in 'ML': cur=(c[1],c[2]); out.append(cur)
        elif c[0]=='Q':
            p0=cur;p1=(c[1],c[2]);p2=(c[3],c[4])
            for i in range(1,n+1):
                t=i/n; out.append(((1-t)**2*p0[0]+2*(1-t)*t*p1[0]+t*t*p2[0],(1-t)**2*p0[1]+2*(1-t)*t*p1[1]+t*t*p2[1]))
            cur=p2
    return out
HORIZON=24.0
D=114.0-HORIZON
W=46.0; AMP=1.4*W; KAP=3.0; U_CAR=D/(84.0-HORIZON)
def road_u(u):  # perspective road: u=1 at the bottom row, larger = further away
    d=D/u; y=HORIZON+d
    hw=max(0.5,W*d/D)
    x=54+AMP*(d/D)*math.sin(KAP*math.log(u/U_CAR))
    return x,y,hw
def road_c(s):  # s in 0..1 mapped onto u in 1..14 (log), kept so the older drawing code still works
    return road_u(14.0**s)
def draw_car(dr,S,cx,cy,K,mono=False,shadow=120):
    """Front view of the car. (cx, cy) is the middle of its bottom edge and K the size, all in design units."""
    W='#FFFFFF'
    def circ(x,y,r,fill=None): dr.ellipse([(x-r)*S,(y-r)*S,(x+r)*S,(y+r)*S],fill=fill)
    def line(p,q,w,fill): dr.line([p[0]*S,p[1]*S,q[0]*S,q[1]*S],fill=fill,width=max(1,int(w*S)))
    def Q(x,y): return (cx+x*K,cy+y*K)
    def tr(cmds):
        out=[]
        for c in cmds:
            if c[0]=='Z': out.append(c)
            else:
                v=[]
                for i in range(1,len(c),2): v+=list(Q(c[i],c[i+1]))
                out.append((c[0],*v))
        return out
    def C(cmds,fill): dr.polygon([(x*S,y*S) for x,y in sample_path(tr(cmds),14)],fill=fill)
    def CL(a,b,w,fill): line(Q(*a),Q(*b),w*K,fill)
    SIL=[('M',-14.2,-3.0),('L',-14.2,-8.4),('Q',-14.2,-10.4,-12.2,-11.0),('L',-9.8,-11.8),('Q',-8.6,-17.6,-5.4,-18.2),('L',5.4,-18.2),('Q',8.6,-17.6,9.8,-11.8),('L',12.2,-11.0),('Q',14.2,-10.4,14.2,-8.4),('L',14.2,-3.0),('Z',)]
    if not mono:
        dr.ellipse([(cx-17*K)*S,(cy-1.8*K)*S,(cx+17*K)*S,(cy+2.4*K)*S],fill=(0,0,0,shadow))
        for sx in (-1,1): C([('M',sx*12.2-2.7,-5.6),('L',sx*12.2+2.7,-5.6),('L',sx*12.2+2.7,0.2),('L',sx*12.2-2.7,0.2),('Z',)],TYRE)
        C(SIL,CAR)
        C([('M',-14.2,-6.2),('Q',0,-5.2,14.2,-6.2),('L',14.2,-3.0),('L',-14.2,-3.0),('Z',)],SHADE)          # lower bumper tone
        for sx in (-1,1): C([('M',sx*10.6-1.6,-13.4),('L',sx*10.6+1.6,-13.4),('L',sx*10.6+1.6,-11.6),('L',sx*10.6-1.6,-11.6),('Z',)],GLASS)  # mirrors
        C([('M',-8.6,-12.4),('Q',-7.6,-16.8,-5.2,-17.3),('L',5.2,-17.3),('Q',7.6,-16.8,8.6,-12.4),('Z',)],GLASS)       # windscreen
        C([('M',-7.2,-13.0),('Q',-6.4,-16.2,-4.8,-16.6),('L',-1.6,-16.6),('L',-3.6,-13.0),('Z',)],(52,92,108))           # reflection
        CL((-3.4,-11.4),(-3.0,-9.0),0.5,SHADE); CL((3.4,-11.4),(3.0,-9.0),0.5,SHADE)                                       # hood creases
        for sx in (-1,1):                                                                                                  # swept headlights
            C([('M',sx*13.6,-9.6),('L',sx*6.0,-9.9),('Q',sx*5.2,-8.4,sx*6.4,-7.2),('L',sx*13.6,-7.6),('Z',)],LIGHT)
            circ(*Q(sx*9.0,-8.5),1.5*K,fill='#F0C75E'); circ(*Q(sx*9.0,-8.5),0.8*K,fill='#FFFFFF')
        C([('M',-5.6,-8.2),('L',5.6,-8.2),('L',4.4,-5.4),('L',-4.4,-5.4),('Z',)],GLASS)                                   # grille
        for yy in (-7.1,-6.2): CL((-4.6,yy),(4.6,yy),0.35,(70,100,112))
        circ(*Q(0,-7.6),0.8*K,fill=(150,165,170))
        C([('M',-7.4,-4.8),('L',7.4,-4.8),('L',6.4,-3.6),('L',-6.4,-3.6),('Z',)],(36,60,68))                              # lower intake
        for sx in (-1,1): circ(*Q(sx*10.4,-4.4),0.9*K,fill=LIGHT)                                                         # fog lights
    else:
        C(SIL,W)
        for sx in (-1,1): C([('M',sx*12.2-2.9,-6.0),('L',sx*12.2+2.9,-6.0),('L',sx*12.2+2.9,0.4),('L',sx*12.2-2.9,0.4),('Z',)],W)

def draw(dr,S,glyph,mono=False,layer='all'):
    def P(pts,fill): dr.polygon([(x*S,y*S) for x,y in pts],fill=fill)
    def circ(cx,cy,r,fill=None,outline=None,w=0): dr.ellipse([(cx-r)*S,(cy-r)*S,(cx+r)*S,(cy+r)*S],fill=fill,outline=outline,width=int(w*S))
    def line(a,b,w,fill): dr.line([a[0]*S,a[1]*S,b[0]*S,b[1]*S],fill=fill,width=max(1,int(w*S)))
    W='#FFFFFF'
    if not mono and layer in ('all','bg'):
        # distant hills
        def hill(base,peak_x,peak_y,w,col):
            pts=[(peak_x-w,base),(peak_x-w*0.55,peak_y+(base-peak_y)*0.45),(peak_x-w*0.15,peak_y+(base-peak_y)*0.12),(peak_x,peak_y),(peak_x+w*0.3,peak_y+(base-peak_y)*0.25),(peak_x+w*0.7,peak_y+(base-peak_y)*0.6),(peak_x+w,base)]
            P(pts,col)
        hill(HORIZON+1,24,9,34,(18,128,127)); hill(HORIZON+1,86,11,32,(18,128,127)); hill(HORIZON+1,54,15,30,(14,110,110)); hill(HORIZON+1,-18,12,34,(18,128,127)); hill(HORIZON+1,126,14,34,(18,128,127))
        dr.rectangle([-40*S,HORIZON*S,150*S,150*S],fill=(15,102,100))
        # road, sampled in u so the far bends are drawn finely
        us=[0.78+(9.0-0.78)*(i/260)**1.8 for i in range(261)]
        L=[];Rr=[]
        for u in us:
            x,y,hw=road_u(u); L.append((x-hw,y)); Rr.append((x+hw,y))
        P(L+Rr[::-1],ROAD)
        # edge lines
        for side in (-1,1):
            pts=[];back=[]
            for u in us:
                x,y,hw=road_u(u); ew=max(0.12,hw*0.035)
                pts.append((x+side*hw*0.93-ew,y)); back.append((x+side*hw*0.93+ew,y))
            P(pts+back[::-1],(200,215,218))
        # centre dashes: equal spacing in the world means equal steps in u
        u=0.84
        while u<7.5:
            u2=u*1.13; pts=[];back=[]
            for k in range(5):
                x,y,hw=road_u(u+(u2-u)*k/4); dw=max(0.2,hw*0.06); pts.append((x-dw,y)); back.append((x+dw,y))
            P(pts+back[::-1],DASH); u*=1.32
    if not mono and layer in ('all','bg'):
        ridge=[(-40,40),(-40,30),(-20,29.5),(14,29),(34,31),(58,28.5),(80,30.5),(100,29),(120,31),(150,29.5),(150,40)]
        P(ridge,(15,102,100))
    if layer=='bg': return
    # car (front view), more styled: rounded roof, sculpted hood, swept headlights, grille, mirrors
    draw_car(dr,S,*road_u(U_CAR)[:2],1.5,mono)
    # magnifier
    mx,my,r=71,37,13
    col=W if mono else AMBER
    hx1,hy1=mx+r*0.72,my+r*0.72; hx2,hy2=83.5,49.5
    if mono:
        circ(mx,my,r+2.4+3.4,fill=(0,0,0,0)); dr.line([hx1*S,hy1*S,hx2*S,hy2*S],fill=(0,0,0,0),width=int(11*S))
    else:
        circ(mx,my,r-1,fill=(255,255,255,56))
    line((hx1,hy1),(hx2,hy2),5.2,col); circ(hx2,hy2,2.6,fill=col)
    circ(mx,my,r+2.4,outline=col,w=4.8)
    if not mono:
        ink='#FFFFFF'
        if glyph=='list':
            for dy in (-5.2,0,5.2):
                circ(mx-6,my+dy,1.25,fill=ink); line((mx-2.8,my+dy),(mx+6.5,my+dy),1.9,ink)
        elif glyph=='partial':
            for k,dy in enumerate((-5.4,0,5.4)):
                if k<2:
                    line((mx-7.6,my+dy+0.2),(mx-6.3,my+dy+1.6),1.5,ink); line((mx-6.3,my+dy+1.6),(mx-3.9,my+dy-1.5),1.5,ink)
                else:
                    dr.rectangle([(mx-7.6)*S,(my+dy-1.7)*S,(mx-4.4)*S,(my+dy+1.5)*S],outline=ink,width=int(1.2*S))
                line((mx-1.8,my+dy),(mx+7,my+dy),1.9,ink)
        else:  # glint
            dr.arc([(mx-r+3.5)*S,(my-r+3.5)*S,(mx+r-3.5)*S,(my+r-3.5)*S],200,265,fill='#FFFFFF',width=int(1.8*S))

def render(glyph,mono=False,size=432,mask='square'):
    S=8
    if mono:
        img=Image.new('RGBA',(N*S,N*S),(0,0,0,0)); dr=ImageDraw.Draw(img); draw(dr,S,glyph,mono=True)
    else:
        img=Image.new('RGBA',(N*S,N*S),(0,0,0,0)); g=ImageDraw.Draw(img)
        for y in range(N*S):
            t=y/(N*S); g.line([(0,y),(N*S,y)],fill=tuple(int(BG_TOP[i]+(BG_BOT[i]-BG_TOP[i])*min(1,t*1.4)) for i in range(3)))
        layer=Image.new('RGBA',img.size,(0,0,0,0)); dr=ImageDraw.Draw(layer,'RGBA'); draw(dr,S,glyph); img=Image.alpha_composite(img,layer)
    img=img.resize((size,size),Image.LANCZOS)
    if mask!='none':
        m=Image.new('L',(size*4,size*4),0); md=ImageDraw.Draw(m)
        if mask=='circle': md.ellipse([0,0,size*4-1,size*4-1],fill=255)
        else: md.rounded_rectangle([0,0,size*4-1,size*4-1],radius=int(size*4*0.30),fill=255)
        m=m.resize((size,size),Image.LANCZOS); out=Image.new('RGBA',(size,size),(0,0,0,0)); out.paste(img,(0,0),m); img=out
    return img

OFF=27  # design units added on every side: the phone shows only the middle 72 of the 108 dp canvas
class Shift:
    """Lets the drawing code keep using design coordinates 0..108 while the canvas is 162 units wide."""
    def __init__(self,dr,ox,oy): self.dr=dr; self.ox=ox; self.oy=oy
    def _s(self,c):
        if c and isinstance(c[0],(tuple,list)): return [(x+self.ox,y+self.oy) for x,y in c]
        return [v+(self.ox if i%2==0 else self.oy) for i,v in enumerate(c)]
    def polygon(self,xy,**kw): self.dr.polygon(self._s(xy),**kw)
    def ellipse(self,xy,**kw): self.dr.ellipse(self._s(xy),**kw)
    def line(self,xy,**kw): self.dr.line(self._s(xy),**kw)
    def rectangle(self,xy,**kw): self.dr.rectangle(self._s(xy),**kw)
    def arc(self,xy,*a,**kw): self.dr.arc(self._s(xy),*a,**kw)

def render_layer(layer,size=432):
    S=6; side=int((N+2*OFF)*S)
    img=Image.new('RGBA',(side,side),(0,0,0,0)); sh=OFF*S
    if layer=='mono':
        draw(Shift(ImageDraw.Draw(img),sh,sh),S,'list',mono=True)
    elif layer=='bg':
        g=ImageDraw.Draw(img)
        for y in range(side):
            t=min(1,max(0,(y/S-OFF)/N)); g.line([(0,y),(side,y)],fill=tuple(int(BG_TOP[i]+(BG_BOT[i]-BG_TOP[i])*min(1,t*1.4)) for i in range(3)))
        top=Image.new('RGBA',img.size,(0,0,0,0)); draw(Shift(ImageDraw.Draw(top,'RGBA'),sh,sh),S,'list',layer='bg'); img=Image.alpha_composite(img,top)
    else:
        draw(Shift(ImageDraw.Draw(img,'RGBA'),sh,sh),S,'list',layer='fg')
    return img.resize((size,size),Image.LANCZOS)

if __name__=='__main__':
    import os
    out=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','app','src','main','res','drawable-nodpi')
    os.makedirs(out,exist_ok=True)
    for layer,name in (('bg','ic_launcher_scene.png'),('fg','ic_launcher_art.png'),('mono','ic_launcher_mono_art.png')):
        render_layer(layer).save(os.path.join(out,name),optimize=True)
    print('wrote icon layers to',out)
