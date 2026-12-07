import json, time, subprocess, urllib.request, websocket, os

EDGE = r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"
if not os.path.exists(EDGE):
    EDGE = r"C:\Program Files\Microsoft\Edge\Application\msedge.exe"

PORT = 9334
proc = subprocess.Popen([EDGE, "--headless=new", "--disable-gpu", f"--remote-debugging-port={PORT}",
                         r"--user-data-dir=C:\Temp\edgeprof2", "--no-first-run", "about:blank"])
time.sleep(6)

with urllib.request.urlopen(f"http://127.0.0.1:{PORT}/json/list", timeout=5) as r:
    tl = json.loads(r.read().decode())
print("targets:", [(t["type"], t["url"]) for t in tl])
ws_url = [t for t in tl if t["type"] == "page"][0]["webSocketDebuggerUrl"]
ws = websocket.create_connection(ws_url, timeout=30)
mid = 0

def send(method, params=None):
    global mid
    mid += 1
    ws.send(json.dumps({"id": mid, "method": method, "params": params or {}}))
    while True:
        msg = json.loads(ws.recv())
        if msg.get("id") == mid:
            return msg

def ev(expr, await_promise=False):
    r = send("Runtime.evaluate", {"expression": expr, "returnByValue": True, "awaitPromise": await_promise})
    res = r.get("result", {})
    if "exceptionDetails" in res:
        return "ERR: " + str(res["exceptionDetails"].get("exception", {}).get("description"))[:200]
    return res.get("result", {}).get("value")

send("Page.enable"); send("Runtime.enable")
print("nav:", send("Page.navigate", {"url": "http://127.0.0.1:8080/student-login.html"}).get("result"))
time.sleep(4)
print("href:", ev("location.href"))
print("ready:", ev("document.readyState"))
print("has api:", ev("typeof api"))
print("body len:", ev("document.body ? document.body.innerText.length : -1"))
print("scripts:", ev("[...document.scripts].map(s=>s.src)"))
ws.close(); proc.terminate()