import json, time, subprocess, urllib.request, websocket, base64, os
EDGE = r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"
PORT = 9338
proc = subprocess.Popen([EDGE, "--headless=new", "--disable-gpu", f"--remote-debugging-port={PORT}",
                         r"--user-data-dir=C:\Temp\edgeprof6", "--no-first-run", "about:blank"])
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
send("Emulation.setDeviceMetricsOverride", {"width": 390, "height": 844, "deviceScaleFactor": 2, "mobile": True})
send("Page.navigate", {"url": "http://127.0.0.1:8080/student-login.html"}); time.sleep(3)
ev("(async()=>{const d=await api('/auth/login','POST',{username:'26070',password:'my26070',role:1},{silent:true});saveLogin(d);return 1;})()", True)
send("Page.navigate", {"url": "http://127.0.0.1:8080/student.html"}); time.sleep(3)
print(ev("""(async()=>{const l=await api('/student/tasks');const t=l.find(x=>x.submitted==0);await openTask(t.taskId);return t.courseName;})()""", True))
print("点第1、2题，滚动到底部：", ev("""(()=>{
const bs=document.querySelectorAll('#qArea .q');
[0,1,2].forEach(i=>{const b=bs[i].querySelector('.scale button');b.click();});
window.scrollTo(0, document.body.scrollHeight);
return {按钮文字:document.getElementById('submitBtn').textContent, 禁用:document.getElementById('submitBtn').disabled,
 answered:document.getElementById('answered')?document.getElementById('answered').textContent:'NULL'};})()"""))
time.sleep(1)
r = send("Page.captureScreenshot", {"format": "png"})
with open(r"E:\代码\student-eval\logs\v6_eval_bottom.png", "wb") as f:
    f.write(base64.b64decode(r["result"]["data"]))
print("shot ok")
ws.close(); proc.terminate()