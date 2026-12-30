from PIL import Image, ImageDraw
base = Image.open(r"E:\dev\NovelDesk\iconsrc\ic_base.png").convert("RGB")
res = r"E:\dev\NovelDesk\composeApp\src\androidMain\res"
for folder, size in [("mipmap-mdpi",48),("mipmap-hdpi",72),("mipmap-xhdpi",96),("mipmap-xxhdpi",144),("mipmap-xxxhdpi",192)]:
    im = base.resize((size,size), Image.LANCZOS)
    im.save(rf"{res}\{folder}\ic_launcher.png")
print("icons ok")
