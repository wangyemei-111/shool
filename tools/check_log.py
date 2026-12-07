import io
for p in [r"E:\代码\student-eval\logs\console.log", r"E:\代码\student-eval\logs\console.err"]:
    try:
        txt = io.open(p, encoding="utf-8", errors="replace").read()
    except FileNotFoundError:
        print("missing", p)
        continue
    lines = [l for l in txt.splitlines() if ("灌入" in l or "初始化" in l or "ERROR" in l or "Exception" in l or "Caused" in l)]
    print("=====", p, "lines:", len(txt.splitlines()))
    for l in lines[-40:]:
        print(l[:300])