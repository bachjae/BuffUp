import sys
from PIL import Image, ImageFilter, ImageChops
INK=(10,15,44)
def make(k, out, size=256, ow=7):
    col=Image.open(f'ex2/{k}_f.png').convert('RGBA'); m=Image.open(f'ex2/{k}_m.png').convert('RGBA').split()[3]
    m=m.point(lambda v:255 if v>110 else 0)
    ring=m.filter(ImageFilter.MaxFilter(ow*2+1))
    base=Image.new('RGBA',col.size,(0,0,0,0)); base.paste(Image.new('RGBA',col.size,INK+(255,)),(0,0),ring)
    shadow=col.copy(); sa=ImageChops.subtract(col.split()[3], ring); shadow.putalpha(sa)
    out_im=Image.alpha_composite(Image.alpha_composite(Image.new('RGBA',col.size,(0,0,0,0)),shadow),base)
    fig=col.copy(); fig.putalpha(ImageChops.multiply(col.split()[3], m.filter(ImageFilter.MaxFilter(3))))
    out_im=Image.alpha_composite(out_im, fig)
    bb=out_im.split()[3].point(lambda v:255 if v>20 else 0).getbbox(); out_im=out_im.crop(bb)
    w,h=out_im.size; s=max(w,h); pad=int(s*0.04); c=Image.new('RGBA',(s+2*pad,s+2*pad),(0,0,0,0)); c.paste(out_im,((s-w)//2+pad,(s-h)//2+pad))
    c=c.resize((size,size),Image.LANCZOS); c.save(out,'WEBP',quality=90,method=6); return c
S=Image.new('RGB',(4*256+5*20,256*2+60),(42,58,121))
for i,k in enumerate(['pushup','squat','situp','jack']):
    c=make(k,f'ex2/ex_{k}.webp'); S.paste(c,(20+i*276,20),c); sm=c.resize((48,48),Image.LANCZOS); S.paste(sm,(20+i*276,300),sm); sm=c.resize((96,96),Image.LANCZOS); S.paste(sm,(90+i*276,300),sm)
S.save('ex2/final.jpg')
