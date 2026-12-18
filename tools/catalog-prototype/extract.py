import sys,re,json,pdfplumber
import numpy as np
from PIL import Image, ImageFilter
pdf_path,out,pages=sys.argv[1],sys.argv[2],[int(p) for p in sys.argv[3].split(',')]
NOIMG=len(sys.argv)>4
DPI=100; s=DPI/72
CODE=re.compile(r'\*?\d{6,7}L?$'); PRICE=re.compile(r'\$[\d,]+$')
res=[]
with pdfplumber.open(pdf_path) as pdf:
  for pn in pages:
    pg=pdf.pages[pn-1]; words=pg.extract_words(keep_blank_chars=False)
    labels=[]
    for i,w in enumerate(words):
      if CODE.match(w['text']):
        # gather lines below within 45pt until price
        blk=[w]; 
        for w2 in words[i+1:i+12]:
          if 0<=w2['top']-w['top']<45 and abs((w2['x0']+w2['x1'])/2-(w['x0']+w['x1'])/2)<45: blk.append(w2)
        price=next((b['text'] for b in blk if PRICE.match(b['text'])),None)
        attrs=' '.join(b['text'] for b in blk[1:] if not PRICE.match(b['text']))
        box=[min(b['x0'] for b in blk),w['top'],max(b['x1'] for b in blk),max(b['bottom'] for b in blk)]
        labels.append(dict(code=w['text'].lstrip('*'),tone_varies=w['text'].startswith('*'),attrs=attrs,price=price,page=pn,box=box))
    if NOIMG: res+=labels; continue
    im=pg.to_image(resolution=DPI).original.convert('RGB'); a=np.asarray(im).astype(int)
    # foreground = differs from local light bg (saturation or darkness)
    mx=a.max(2); mn=a.min(2); fg=((mx-mn)>40)|(mx<150)
    for l in labels: # mask text label areas
      x0,y0,x1,y1=[int(v*s) for v in l['box']]; fg[max(0,y0-4):y1+12,max(0,x0-15):x1+6]=False
    fgimg=Image.fromarray((fg*255).astype('uint8')).filter(ImageFilter.MaxFilter(9))
    f=np.asarray(fgimg)>0
    # nearest-label assignment of foreground pixels (voronoi), bbox per label
    ys,xs=np.nonzero(f)
    if len(labels):
      cs=np.array([[ (l['box'][0]+l['box'][2])/2*s,(l['box'][1]+l['box'][3])/2*s] for l in labels])
      d=(xs[:,None]-cs[None,:,0])**2+(ys[:,None]-cs[None,:,1])**2; k=d.argmin(1)
      for j,l in enumerate(labels):
        m=k==j
        if m.sum()<50: l['photo']=None; continue
        X,Y=xs[m],ys[m]; bb=[int(np.percentile(X,1)),int(np.percentile(Y,1)),int(np.percentile(X,99)),int(np.percentile(Y,99))]
        l['photo']=bb; im.crop(bb).save(f"{out}/{l['code']}.jpg")
    res+=labels
json.dump(res,open(f'{out}/items.json','w'),indent=1,ensure_ascii=False)
for l in res: print(l['page'],l['code'],l['tone_varies'],l['attrs'],l['price'],l.get('photo'))
