"""Builds the Android icon layers from art/icon_window.png. Run from the project folder:  python tools/build_icon_layers.py

art/icon_window.png is what a phone shows inside its icon mask (the middle 72 of the 108 dp canvas). It started from
tools/make_icon.py, was edited by the author, and then had its car redrawn lower and larger.
The background layer is that picture with its edges mirrored outward to fill the full 108 dp canvas. The foreground
layer is empty. The single-colour layer for Android 13 themed icons is drawn from the same positions as the picture.
Needs: Pillow, numpy."""
import os, sys
import numpy as np
from PIL import Image, ImageDraw
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
import make_icon

ROOT=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..')
OUT=os.path.join(ROOT,'app','src','main','res','drawable-nodpi')
WIN=432            # art/icon_window.png is 432 px square
CANVAS=432         # each layer is 108 dp at 4 px per dp
INNER=288          # 72 dp
PAD=(CANVAS-INNER)//2
CAR=(192,370,8.2)  # middle of the car's bottom edge (x, y) and size, in window pixels
LENS=(302,120,84,24)  # centre x, y, outer radius, ring thickness
HANDLE=((354,172),(381,199),26)

def window_to_canvas(img):
    """Scales a 432 px window picture to 288 px and puts it in the middle of a 432 px canvas."""
    small=img.resize((INNER,INNER),Image.LANCZOS)
    out=Image.new(img.mode,(CANVAS,CANVAS),(0,0,0,0) if img.mode=='RGBA' else 0)
    out.paste(small,(PAD,PAD)); return out

def background():
    a=np.array(Image.open(os.path.join(ROOT,'art','icon_window.png')).convert('RGB').resize((INNER,INNER),Image.LANCZOS))
    a=np.pad(a,((PAD,PAD),(PAD,PAD),(0,0)),mode='reflect')
    return Image.fromarray(a)

def mono():
    S=4
    img=Image.new('RGBA',(WIN*S,WIN*S),(0,0,0,0)); dr=ImageDraw.Draw(img)
    make_icon.draw_car(dr,S,CAR[0],CAR[1],CAR[2],mono=True)   # draw_car scales by S itself
    cx,cy,r,t=LENS; c=r-t/2
    dr.ellipse([(cx-r)*S,(cy-r)*S,(cx+r)*S,(cy+r)*S],fill='#FFFFFF')
    dr.ellipse([(cx-r+t)*S,(cy-r+t)*S,(cx+r-t)*S,(cy+r-t)*S],fill=(0,0,0,0))
    (x1,y1),(x2,y2),w=HANDLE
    dr.line([x1*S,y1*S,x2*S,y2*S],fill='#FFFFFF',width=int(w*S)); dr.ellipse([(x2-w/2)*S,(y2-w/2)*S,(x2+w/2)*S,(y2+w/2)*S],fill='#FFFFFF')
    return window_to_canvas(img.resize((WIN,WIN),Image.LANCZOS))

if __name__=='__main__':
    os.makedirs(OUT,exist_ok=True)
    background().save(os.path.join(OUT,'ic_launcher_scene.png'),optimize=True)
    Image.new('RGBA',(CANVAS,CANVAS),(0,0,0,0)).save(os.path.join(OUT,'ic_launcher_art.png'),optimize=True)
    mono().save(os.path.join(OUT,'ic_launcher_mono_art.png'),optimize=True)
    print('wrote icon layers to',os.path.normpath(OUT))
