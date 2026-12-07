import json, time, subprocess, urllib.request, websocket, base64
EDGE = r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"
PORT = 9339
proc = subprocess.Popen([EDGE, "--headless=new", "--disable-gpu", f"--remote-debugging-port={PORT}",
                         r"--user-data-dir=C:\Temp\edgeprof7", "--no-first-run", "about:blank"])
time.sleep(6)
with urllib.request.urlopen(f"http://127.0.0.1:{PORT}/json/list", timeout=5) as r:
    tl = json.loads(r.read().decode())
ws_url = [t for t in tl if t["type"] == "page" and t["url"] == "about:blank"][0]["webSocketDebuggerUrl"]
ws = websocket.create_connection(ws_url, timeout=30)
mid = 0
def send(m, p=None):
    global mid
    mid += 1
    ws.send(json.dumps({"id": mid, "method": m, "params": p or {}}))
    while True:
        msg = json.loads(ws.recv())
        if msg.get("id") == mid:
            return msg
def ev(e, ap=False):
    r = send("Runtime.evaluate", {"expression": e, "returnByValue": True, "awaitPromise": ap})
    res = r.get("result", {})
    if "exceptionDetails" in res:
        return "ERR: " + str(res["exceptionDetails"].get("exception", {}).get("description"))[:300]
    return res.get("result", {}).get("value")
send("Page.enable"); send("Runtime.enable")
send("Emulation.setDeviceMetricsOverride", {"width": 1280, "height": 900, "deviceScaleFactor": 1, "mobile": False})
send("Page.navigate", {"url": "http://127.0.0.1:8080/admin-login.html"}); time.sleep(3)
print(ev("(async()=>{const d=await api('/auth/login','POST',{username:'admin',password:'MYzzjwc111',role:3},{silent:true});saveLogin(d);const l=await api('/admin/teachers');return l.length;})()", True))
send("Page.navigate", {"url": "http://127.0.0.1:8080/admin-teacher.html?id=12"}); time.sleep(3)
print(ev("({标题:document.getElementById('title').textContent, 行数:document.querySelectorAll('#recBody tr').length})"))
r = send("Page.captureScreenshot", {"format": "png", "captureBeyondViewport": True})
with open(r"E:\代码\student-eval\logs\v7_admin_teacher_pc.png", "wb") as f:
    f.write(base64.b64decode(r["result"]["data"]))
print("shot ok")
ws.close(); proc.terminate()
