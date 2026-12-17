#!/usr/bin/env python3
import json, math, os
from pathlib import Path

import cv2
import numpy as np
from PIL import Image
from rembg import remove, new_session

ROOT = Path(__file__).resolve().parent
SRC_CANDIDATES = [ROOT/'profesora_apose.png', ROOT/'Imagen pegada (2).png', ROOT/'Imagen pegada.png']
SRC = next((p for p in SRC_CANDIDATES if p.exists()), None)
if SRC is None:
    raise SystemExit('No source image found')
OUT_PIECES = ROOT/'piezas_rig'
OUT_PIECES.mkdir(exist_ok=True)

print('source', SRC)

# 1) Extraction with rembg isnet-anime
session = new_session('isnet-anime')
src_img = Image.open(SRC).convert('RGBA')
base = remove(src_img, session=session).convert('RGBA')
base_path = ROOT/'profesora_apose_base.png'
base.save(base_path)
print('saved', base_path)

W,H = base.size
arr = np.array(base)
bgr = cv2.cvtColor(arr, cv2.COLOR_RGBA2BGRA)
alpha = arr[...,3]
mask = (alpha > 8).astype(np.uint8) * 255

ys,xs = np.where(mask>0)
x0,y0,x1,y1 = int(xs.min()), int(ys.min()), int(xs.max()), int(ys.max())
bw,bh = x1-x0+1, y1-y0+1
print('bbox', x0,y0,x1,y1,bw,bh)

# helper functions

def rgba(arr4):
    return Image.fromarray(arr4.astype(np.uint8), 'RGBA')

def empty():
    return np.zeros((H,W,4), dtype=np.uint8)

def save_piece(name, arr4):
    im = rgba(arr4)
    # crop to content but keep some padding
    a = np.array(im)[...,3]
    ys2,xs2 = np.where(a>0)
    if len(xs2):
        pad=12
        xa=max(0,int(xs2.min())-pad); ya=max(0,int(ys2.min())-pad)
        xb=min(W,int(xs2.max())+1+pad); yb=min(H,int(ys2.max())+1+pad)
        im2 = im.crop((xa,ya,xb,yb))
    else:
        im2 = Image.new('RGBA',(1,1),(0,0,0,0))
        xa=ya=0
    path = OUT_PIECES/f'{name}.png'
    im2.save(path)
    print('piece', name, im2.size)
    return im2, (xa,ya)

def inpaint_rgba(arr4, fill_mask):
    # fill_mask: 255 where to inpaint
    if fill_mask.max()==0:
        return arr4
    rgb = cv2.cvtColor(arr4, cv2.COLOR_RGBA2RGB)
    # only inpaint where alpha is 0 or fill_mask requests
    m = (fill_mask>0).astype(np.uint8)*255
    inpainted = cv2.inpaint(rgb, m, 3, cv2.INPAINT_TELEA)
    out = arr4.copy()
    # set pixels where mask and previously transparent
    idx = (m>0)
    out[idx, :3] = inpainted[idx]
    out[idx, 3] = 255
    return out

def dilate(m, k=5):
    return cv2.dilate(m, np.ones((k,k),np.uint8), iterations=1)

def erode(m,k=3):
    return cv2.erode(m, np.ones((k,k),np.uint8), iterations=1)

# Color-based rough segmentation in HSV
hsv = cv2.cvtColor(arr[...,:3], cv2.COLOR_RGB2HSV)
Hc,Sc,Vc = hsv[...,0], hsv[...,1], hsv[...,2]
skin = ((Hc>=0)&(Hc<=25)&(Sc>=20)&(Sc<=170)&(Vc>=80)&(mask>0)).astype(np.uint8)*255
hair_silver = ((Sc<60)&(Vc>120)&(mask>0)).astype(np.uint8)*255
dark = ((Vc<90)&(mask>0)).astype(np.uint8)*255

# Geometric bands for A-pose (heuristic)
char = mask>0
Yg,Xg = np.ogrid[:H,:W]
head_y2 = y0 + int(bh*0.23)
neck_y2 = y0 + int(bh*0.28)
shoulder_y = y0 + int(bh*0.30)
chest_y2 = y0 + int(bh*0.45)
waist_y = y0 + int(bh*0.52)
hip_y = y0 + int(bh*0.58)
knee_y = y0 + int(bh*0.78)
cx = (x0+x1)//2

# Region masks
head_r = char & (Yg <= head_y2)
neck_r = char & (Yg >= y0+int(bh*0.20)) & (Yg <= shoulder_y) & (Xg >= cx-int(bw*0.12)) & (Xg <= cx+int(bw*0.12))
torso_r = char & (Yg >= shoulder_y-int(bh*0.02)) & (Yg <= waist_y)
skirt_r = char & (Yg >= waist_y-int(bh*0.02)) & (Yg <= hip_y+int(bh*0.08))
legs_r = char & (Yg >= hip_y) 
arms_r = char & (Yg >= shoulder_y-int(bh*0.01)) & (Yg <= hip_y+int(bh*0.05)) & ((Xg < cx-int(bw*0.18)) | (Xg > cx+int(bw*0.18)))
# refine arms: exclude central torso
arms_r = arms_r & (~torso_r | ((Xg < cx-int(bw*0.22)) | (Xg > cx+int(bw*0.22))))

# Hair regions (upper)
hair_r = char & (Yg <= neck_y2) & (hair_silver>0 | (Sc<80))
hair_front_r = hair_r & (Yg <= y0+int(bh*0.14))
hair_back_r = hair_r & (~hair_front_r)
hair_side_l = hair_r & (Xg < cx-int(bw*0.08))
hair_side_rmask = hair_r & (Xg > cx+int(bw*0.08))

# Face area inside head
face_r = char & (Yg >= y0+int(bh*0.08)) & (Yg <= head_y2) & (Xg >= cx-int(bw*0.14)) & (Xg <= cx+int(bw*0.14))
# eyes/mouth approximate
eye_y1 = y0+int(bh*0.13); eye_y2=y0+int(bh*0.17)
mouth_y1=y0+int(bh*0.19); mouth_y2=y0+int(bh*0.22)
left_eye_r = face_r & (Yg>=eye_y1)&(Yg<=eye_y2)&(Xg>=cx-int(bw*0.11))&(Xg<=cx-int(bw*0.02))
right_eye_r = face_r & (Yg>=eye_y1)&(Yg<=eye_y2)&(Xg>=cx+int(bw*0.02))&(Xg<=cx+int(bw*0.11))
mouth_r = face_r & (Yg>=mouth_y1)&(Yg<=mouth_y2)&(Xg>=cx-int(bw*0.05))&(Xg<=cx+int(bw*0.05))
brow_r = face_r & (Yg>=y0+int(bh*0.11))&(Yg<=y0+int(bh*0.13))
glasses_r = face_r & (Yg>=eye_y1-int(bh*0.01))&(Yg<=eye_y2+int(bh*0.01))&(Xg>=cx-int(bw*0.13))&(Xg<=cx+int(bw*0.13)) & ((Sc<40)|(Vc<120)|(Hc<30))

pieces = {}

# piernas_botas_completas - each leg extended upward under skirt
for side,namex in [('izq','pierna_bota_izq'),('der','pierna_bota_der')]:
    if side=='izq':
        lr = legs_r & (Xg < cx)
    else:
        lr = legs_r & (Xg >= cx)
    p = empty(); p[lr]=arr[lr]
    # extend upward into skirt area by inpainting from leg top
    ext_r = skirt_r & ((Xg < cx) if side=='izq' else (Xg>=cx))
    ext_mask = (ext_r & (p[...,3]==0)).astype(np.uint8)*255
    p = inpaint_rgba(p, ext_mask)
    im,_ = save_piece(namex, p)
    pieces[namex]=im
# combine as one piece too
legL = np.array(Image.open(OUT_PIECES/'pierna_bota_izq.png').convert('RGBA'))
legR = np.array(Image.open(OUT_PIECES/'pierna_bota_der.png').convert('RGBA'))
# rebuild on full canvas for atlas mapping simplicity
# we'll keep individual; also create combined
comb = empty()
lrm = legs_r & (Xg < cx); rrm=legs_r&(Xg>=cx)
comb[lrm]=arr[lrm]; comb[rrm]=arr[rrm]
for side_mask in [lrm,rrm]:
    ext = skirt_r & side_mask & (comb[...,3]==0)
    comb = inpaint_rgba(comb, ext.astype(np.uint8)*255)
save_piece('piernas_botas_completas', comb)

# cuello_clavicula
neckp = empty(); neckp[neck_r]=arr[neck_r]
# extend up and down a bit
up_ext = (char & (Yg>=y0+int(bh*0.17))&(Yg<y0+int(bh*0.20))&(Xg>=cx-int(bw*0.12))&(Xg<=cx+int(bw*0.12))&(neckp[...,3]==0)).astype(np.uint8)*255
down_ext = (char & (Yg>shoulder_y)&(Yg<=chest_y2)&(Xg>=cx-int(bw*0.16))&(Xg<=cx+int(bw*0.16))&(neckp[...,3]==0)).astype(np.uint8)*255
neckp = inpaint_rgba(neckp, up_ext)
neckp = inpaint_rgba(neckp, down_ext)
save_piece('cuello_clavicula', neckp)

# rostro_vacio - face without eyes/brows/mouth/glasses, inpainted
facep = empty(); facep[face_r]=arr[face_r]
remove_r = (left_eye_r|right_eye_r|mouth_r|brow_r|glasses_r).astype(np.uint8)*255
# clear those areas then inpaint
facep[remove_r>0] = [0,0,0,0]
# inpaint holes
hole = ((remove_r>0) & (face_r)).astype(np.uint8)*255
facep = inpaint_rgba(facep, hole)
save_piece('rostro_vacio', facep)

# rasgos_faciales
def save_masked(name, m):
    p=empty(); p[m]=arr[m]; save_piece(name,p)
save_masked('ojo_iris_izq', left_eye_r)
save_masked('ojo_iris_der', right_eye_r)
# pupils/lines/sclera/eyelids - approximate subdivisions
for side,er in [('izq',left_eye_r),('der',right_eye_r)]:
    ys2,xs2=np.where(er)
    if len(xs2)==0: continue
    ex0,ey0e,ex1,ey1e=xs2.min(),ys2.min(),xs2.max(),ys2.max()
    ehh=ey1e-ey0e+1; eww=ex1-ex0+1
    cy2e, cx2e=(ey0e+ey1e)//2,(ex0+ex1)//2
    Y2,X2=np.ogrid[:H,:W]
    pup = er & ((X2-cx2e)**2/(max(1,(eww*0.15))**2) + (Y2-cy2e)**2/(max(1,(ehh*0.25))**2) <= 1)
    scl = er & (~pup)
    up_lid = er & (Y2 <= ey0e+int(ehh*0.25))
    lo_lid = er & (Y2 >= ey1e-int(ehh*0.2))
    save_masked(f'pupila_{side}', pup)
    save_masked(f'esclerotica_{side}', scl)
    save_masked(f'parpado_sup_{side}', up_lid)
    save_masked(f'parpado_inf_{side}', lo_lid)
    save_masked(f'pestanas_{side}', up_lid)

save_masked('ceja_izq', brow_r & (Xg < cx))
save_masked('ceja_der', brow_r & (Xg >= cx))
save_masked('boca_cerrada', mouth_r)
# boca_abierta - same patch, user will edit; create a slightly larger variant
mouth_open = mouth_r.copy()
save_masked('boca_abierta', mouth_open)
save_masked('gafas', glasses_r)

# torso_chaqueta
torsop = empty(); torsop[torso_r]=arr[torso_r]
# fill shoulder edges where arms were
shoulder_fill = (arms_r & (Yg>=shoulder_y)&(Yg<=shoulder_y+int(bh*0.08))&(torsop[...,3]==0)).astype(np.uint8)*255
torsop = inpaint_rgba(torsop, shoulder_fill)
# fill neck hole behind
neck_fill = (neck_r & (torsop[...,3]==0)).astype(np.uint8)*255
torsop = inpaint_rgba(torsop, neck_fill)
save_piece('torso_chaqueta', torsop)

# falda
skirtp = empty(); skirtp[skirt_r]=arr[skirt_r]
# reconstruct waist upward
waist_fill = (char & (Yg>=waist_y-int(bh*0.06))&(Yg<waist_y)&(Xg>=cx-int(bw*0.25))&(Xg<=cx+int(bw*0.25))&(skirtp[...,3]==0)).astype(np.uint8)*255
skirtp = inpaint_rgba(skirtp, waist_fill)
save_piece('falda', skirtp)

# brazos_articulados - split left/right into upper, forearm, hand
for side, cond in [('izq', Xg < cx-int(bw*0.05)), ('der', Xg > cx+int(bw*0.05))]:
    arm = arms_r & cond
    ys2,xs2=np.where(arm)
    if len(xs2)==0:
        for part in ['hombro_brazo_superior','antebrazo_codo','mano_relajada']:
            save_piece(f'{part}_{side}', empty())
        continue
    ay0,ay1=ys2.min(),ys2.max()
    ah=ay1-ay0+1
    upper = arm & (Yg < ay0+int(ah*0.38))
    fore = arm & (Yg >= ay0+int(ah*0.33)) & (Yg < ay0+int(ah*0.72))
    hand = arm & (Yg >= ay0+int(ah*0.67))
    for part,m in [('hombro_brazo_superior',upper),('antebrazo_codo',fore),('mano_relajada',hand)]:
        p=empty(); p[m]=arr[m]
        # smooth overlap edges
        pm=(p[...,3]>0).astype(np.uint8)*255
        pm=cv2.GaussianBlur(pm,(5,5),0)
        p[...,3]=pm
        save_piece(f'{part}_{side}', p)

# cabello_modular
save_masked('flequillo_frontal', hair_front_r)
save_masked('mechon_lateral_izq', hair_side_l & (Yg>=y0+int(bh*0.08))&(Yg<=y0+int(bh*0.35)))
save_masked('mechon_lateral_der', hair_side_rmask & (Yg>=y0+int(bh*0.08))&(Yg<=y0+int(bh*0.35)))
# moño trasero / coleta / masa fondo - heuristic upper-back splits
back_hair = char & (Yg>=y0) & (Yg<=y0+int(bh*0.45)) & (hair_silver>0 | (Sc<70)&(Vc>80))
save_masked('mono_trasero', back_hair & (Yg<=y0+int(bh*0.18)) & (Xg>=cx-int(bw*0.12))&(Xg<=cx+int(bw*0.12)))
save_masked('coleta_degradado', back_hair & (Yg>y0+int(bh*0.18)) & (Xg>=cx-int(bw*0.10))&(Xg<=cx+int(bw*0.10)))
save_masked('cabello_fondo', back_hair & (~(back_hair & (Yg<=y0+int(bh*0.18)) & (Xg>=cx-int(bw*0.12))&(Xg<=cx+int(bw*0.12)))) & (~(back_hair & (Yg>y0+int(bh*0.18)) & (Xg>=cx-int(bw*0.10))&(Xg<=cx+int(bw*0.10)))))

# 3) Texture Atlases
ATLAS_SIZE=2048
PADDING=8

def pack_atlas(piece_names, atlas_name):
    # collect images
    items=[]
    for n in piece_names:
        p=OUT_PIECES/f'{n}.png'
        if not p.exists():
            # try to find close match
            continue
        im=Image.open(p).convert('RGBA')
        items.append((n,im))
    # simple shelf pack
    items.sort(key=lambda x: x[1].size[1], reverse=True)
    atlas=Image.new('RGBA',(ATLAS_SIZE,ATLAS_SIZE),(0,0,0,0))
    x=y=row_h=0
    placements={}
    for n,im in items:
        iw,ih=im.size
        if iw+PADDING>ATLAS_SIZE or ih+PADDING>ATLAS_SIZE:
            # scale down if too big
            scale=min((ATLAS_SIZE-PADDING)/iw,(ATLAS_SIZE-PADDING)/ih)
            im=im.resize((max(1,int(iw*scale)),max(1,int(ih*scale))), Image.LANCZOS)
            iw,ih=im.size
        if x+iw+PADDING>ATLAS_SIZE:
            x=0; y+=row_h+PADDING; row_h=0
        if y+ih+PADDING>ATLAS_SIZE:
            print('WARN atlas overflow', atlas_name, n)
            continue
        atlas.paste(im,(x,y),im)
        placements[n]={'x':x,'y':y,'width':iw,'height':ih,'atlas':atlas_name}
        x+=iw+PADDING
        row_h=max(row_h,ih)
    outp=ROOT/f'{atlas_name}.png'
    atlas.save(outp)
    print('atlas', outp, len(placements))
    return placements

atlas00_names=['piernas_botas_completas','pierna_bota_izq','pierna_bota_der','cuello_clavicula','rostro_vacio',
 'ojo_iris_izq','ojo_iris_der','pupila_izq','pupila_der','esclerotica_izq','esclerotica_der',
 'parpado_sup_izq','parpado_sup_der','parpado_inf_izq','parpado_inf_der','pestanas_izq','pestanas_der',
 'ceja_izq','ceja_der','boca_cerrada','boca_abierta','gafas',
 'hombro_brazo_superior_izq','antebrazo_codo_izq','mano_relajada_izq',
 'hombro_brazo_superior_der','antebrazo_codo_der','mano_relajada_der']
atlas01_names=['torso_chaqueta','falda','flequillo_frontal','mechon_lateral_izq','mechon_lateral_der','mono_trasero','coleta_degradado','cabello_fondo']

p0=pack_atlas(atlas00_names,'atlas_00_cuerpo_rostro')
p1=pack_atlas(atlas01_names,'atlas_01_ropa_cabello')
allp={**p0,**p1}
(ROOT/'atlas_data.json').write_text(json.dumps(allp, ensure_ascii=False, indent=2))
print('atlas_data.json entries', len(allp))
print('done')
