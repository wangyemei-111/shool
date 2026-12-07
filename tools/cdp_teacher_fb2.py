import json, time, subprocess, urllib.request, websocket, base64
EDGE = r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"
PORT = 9341
proc = subprocess.Popen([EDGE, "--headless=new", "--disable-gpu", f"--remote-debugging-port={PORT}",
                         r"--user-data-dir=C:\Temp\edgeprof9", "--no-first-run", "about:blank"])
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
        return "ERR: " + str(res["exceptionDetails"].get("exception", {}).get("description"))[:400]
    return res.get("result", {}).get("value")

send("Page.enable"); send("Runtime.enable")
send("Emulation.setDeviceMetricsOverride", {"width": 900, "height": 1000, "deviceScaleFactor": 1, "mobile": False})
send("Page.navigate", {"url": "http://127.0.0.1:8080/teacher-login.html"}); time.sleep(3)
print(ev("(async()=>{const d=await api('/auth/login','POST',{username:'T11',password:'123456',role:2},{silent:true});saveLogin(d);return d.name;})()", True))
send("Page.navigate", {"url": "http://127.0.0.1:8080/teacher.html"}); time.sleep(3)
print(ev("""(async()=>{const cards=[...document.querySelectorAll('#taskList .card')];
const c=cards.find(x=>x.textContent.includes('新能源汽车'));c.click();await new Promise(r=>setTimeout(r,1500));
document.getElementById('dFeedback').scrollIntoView({block:'start'});
await new Promise(r=>setTimeout(r,500));
return document.getElementById('dFeedback').innerText.replace(/\\s+/g,' ').slice(0,300);})()""", True))
r = send("Page.captureScreenshot", {"format": "png"})
with open(r"E:\代码\student-eval\logs\v10_teacher_feedback.png", "wb") as f:
    f.write(base64.b64decode(r["result"]["data"]))
print("shot ok")
ws.close(); proc.terminate()

