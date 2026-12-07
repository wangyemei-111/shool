from PIL import Image
import os

src = r"D:\聊天平台\聊天记录\微信\xwechat_files\wxid_5nmkptxdfpml22_4ff9\temp\RWTemp\2026-12\9e20f478899dc29eb19741386f9343c8\26abe4695018c0069ac8ea9ccd0e5506.jpg"
out = r"E:\代码\student-eval\logs"
os.makedirs(out, exist_ok=True)
im = Image.open(src)
print("size", im.size)
W, H = im.size

# 四个专业块，按图片比例切分（含表头行）
bands = {
    "cls_xny": (0.06, 0.00, 0.98, 0.28),
    "cls_sm":  (0.06, 0.26, 0.98, 0.50),
    "cls_mr":  (0.06, 0.49, 0.98, 0.73),
    "cls_sx":  (0.06, 0.72, 0.98, 0.99),
}
for name, (l, t, r, b) in bands.items():
    box = (int(l * W), int(t * H), int(r * W), int(b * H))
    crop = im.crop(box)
    crop = crop.resize((int(crop.width * 1.7), int(crop.height * 1.7)), Image.LANCZOS)
    p = os.path.join(out, name + ".png")
    crop.save(p)
    print(p, crop.size)