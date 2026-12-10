"""Redraws the road and the car on art/icon_window.png so the car sits on the road. Run from the project folder:
    python tools/redraw_road.py
Everything above the horizon, and the magnifier, are left exactly as they are. Needs: Pillow, numpy."""
import os, sys, math
import numpy as np
from PIL import Image, ImageDraw
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
import make_icon

ROOT=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..')
PATH=os.path.join(ROOT,'art','icon_window.png')
GROUND=(15,102,100)
ROAD=(34,37,40)            # charcoal black
EDGE=(205,218,221); DASH=(255,255,255); AMBER=(245,183,0)
HORIZON=135.5              # row where the ground meets the hills
CAR=(192,370,8.2)          # middle of the car's bottom edge (x, y) and size, in pixels
LENS=(302,120,84.2)        # centre x, y and the outer radius of the ring
HANDLE=((354,172),(381,199),14.5)
FADE=85.0                  # rows over which the road fades out above the car
W=190.0                    # road half-width at the bottom row
AMP=1.15*W                 # how far the road swings sideways
KAP=3.0                    # how quickly it winds
D=432-HORIZON
U_CAR=D/(CAR[1]-HORIZON)

def road_at(y):
    d=max(0.5,y-HORIZON); u=D/d
    return CAR[0]+AMP*(d/D)*math.sin(KAP*math.log(u/U_CAR)), max(0.6,W*d/D), u

def protect_mask(shape):
    yy,xx=np.mgrid[0:shape[0],0:shape[1]]
    m=((xx-LENS[0])**2+(yy-LENS[1])**2)<=LENS[2]**2
    (x1,y1),(x2,y2),r=HANDLE; dx,dy=x2-x1,y2-y1; t=np.clip(((xx-x1)*dx+(yy-y1)*dy)/(dx*dx+dy*dy),0,1)
    return m|(((xx-(x1+t*dx))**2+(yy-(y1+t*dy))**2)<=r*r)

def main():
    base=Image.open(PATH).convert('RGB'); a=np.array(base)
    keep=protect_mask(a.shape[:2])
    ground=a.copy(); ground[int(HORIZON)+1:,:]=GROUND
    scene=Image.fromarray(ground).convert('RGBA')
    S=4; layer=Image.new('RGBA',(432*S,432*S),(0,0,0,0)); dr=ImageDraw.Draw(layer,'RGBA')
    TOP=HORIZON+0.6
    ys=np.concatenate([np.linspace(TOP,200,300),np.linspace(200,470,200)[1:]])
    L=[];R=[]
    for y in ys:
        x,hw,_=road_at(y); L.append(((x-hw)*S,y*S)); R.append(((x+hw)*S,y*S))
    dr.polygon(L+R[::-1],fill=ROAD+(255,))
    for side in (-1,1):
        P1=[];P2=[]
        for y in ys:
            x,hw,_=road_at(y); w=max(0.9,hw*0.022); P1.append(((x+side*hw*0.93-w)*S,y*S)); P2.append(((x+side*hw*0.93+w)*S,y*S))
        dr.polygon(P1+P2[::-1],fill=EDGE+(255,))
    u=0.78
    while u<12:
        pts=[];back=[]
        for k in range(6):
            uu=u*(1+0.12*k/5); d=D/uu; y=HORIZON+d
            if y<TOP: continue
            x,hw,_=road_at(y); dw=max(0.5,hw*0.035); pts.append(((x-dw)*S,y*S)); back.append(((x+dw)*S,y*S))
        dr.polygon(pts+back[::-1],fill=DASH+(255,)); u*=1.34
    road=np.array(layer.resize((432,432),Image.LANCZOS)).astype(float)
    t=np.clip((np.arange(432)-HORIZON)/FADE,0,1); road[:,:,3]*=(t*t*(3-2*t))[:,None]   # fade the road out toward the horizon
    scene=Image.alpha_composite(scene,Image.fromarray(road.astype(np.uint8)))
    car=Image.new('RGBA',(432*S,432*S),(0,0,0,0)); make_icon.draw_car(ImageDraw.Draw(car,'RGBA'),S,CAR[0],CAR[1],CAR[2],shadow=170)
    scene=Image.alpha_composite(scene,car.resize((432,432),Image.LANCZOS))
    out=np.array(scene.convert('RGB')); out[keep]=a[keep]          # put the magnifier back untouched
    # redraw the soft outer edge of the ring so it blends with the new ground instead of the old road
    S2=8; m=Image.new('L',(432*S2,432*S2),0); md=ImageDraw.Draw(m); cx,cy,_=LENS
    md.ellipse([(cx-84.2)*S2,(cy-84.2)*S2,(cx+84.2)*S2,(cy+84.2)*S2],fill=255)
    md.ellipse([(cx-60.2)*S2,(cy-60.2)*S2,(cx+60.2)*S2,(cy+60.2)*S2],fill=0)
    m=np.array(m.resize((432,432),Image.LANCZOS)).astype(float)[:,:,None]/255
    ring=np.array(AMBER,float)[None,None,:]
    band=(np.hypot(*np.mgrid[0:432,0:432][::-1]-np.array([cx,cy])[:,None,None])>70)[:,:,None]
    out=np.where(band&(m>0),(out*(1-m)+ring*m).astype(np.uint8),out)
    Image.fromarray(out).save(PATH); print('wrote',os.path.normpath(PATH))

if __name__=='__main__': main()
