from PIL import Image
src=r"E:\dev\NovelDesk\iconsrc\user_icon.png"
im=Image.open(src).convert("RGB")
bg=im.getpixel((5,5))
W,H=im.size
def diff(p,q): return max(abs(p[i]-q[i]) for i in range(3))
# 找卡片边界：与背景差异明显的行列
left=0
for x in range(W):
    if any(diff(im.getpixel((x,y)),bg)>8 for y in range(0,H,40)): left=x; break
right=W-1
for x in range(W-1,-1,-1):
    if any(diff(im.getpixel((x,y)),bg)>8 for y in range(0,H,40)): right=x; break
top=0
for y in range(H):
    if any(diff(im.getpixel((x,y)),bg)>8 for x in range(0,W,40)): top=y; break
bottom=H-1
for y in range(H-1,-1,-1):
    if any(diff(im.getpixel((x,y)),bg)>8 for x in range(0,W,40)): bottom=y; break
print("bg",bg,"box",left,top,right,bottom)
card=im.crop((left,top,right+1,bottom+1))
side=max(card.size)
sq=Image.new("RGB",(side,side),card.getpixel((5,5)))
sq.paste(card,((side-card.width)//2,(side-card.height)//2))
sq.resize((1024,1024),Image.LANCZOS).save(r"E:\dev\NovelDesk\iconsrc\ic_base.png")
print("saved", sq.size)
