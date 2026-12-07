import json, time, subprocess, urllib.request, websocket, os

EDGE = r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"
PORT = 9335
proc = subprocess.Popen([EDGE, "--headless=new", "--disable-gpu", f"--remote-debugging-port={PORT}",
                         r"--user-data-dir=C:\Temp\edgeprof3", "--no-first-run", "about:blank"])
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
def ev(e, await_promise=False):
    r = send("Runtime.evaluate", {"expression": e, "returnByValue": True, "awaitPromise": await_promise})
    res = r.get("result", {})
    if "exceptionDetails" in res:
        return "ERR: " + str(res["exceptionDetails"].get("exception", {}).get("description"))[:800]
    return res.get("result", {}).get("value")

send("Page.enable"); send("Runtime.enable")
send("Page.navigate", {"url": "http://127.0.0.1:8080/student-login.html"}); time.sleep(3)
ev("""(async()=>{const d=await api('/auth/login','POST',{username:'26068',password:'my26068',role:1},{silent:true});saveLogin(d);return 1;})()""", True)
send("Page.navigate", {"url": "http://127.0.0.1:8080/student.html"}); time.sleep(3)

# 第一次：完整作答并提交
print(ev("""(async()=>{const l=await api('/student/tasks');const t=l.find(x=>x.submitted==0);await openTask(t.taskId);
const inds=current.indicators;inds.forEach(i=>{const b=document.querySelector('[data-ind="'+i.id+'"] button:last-child');pick(i.id,5,b);});
pickOverall(5,document.querySelector('#overallScale button'));await submitEval();return 'submitted '+t.courseName;})()""", True))
time.sleep(2)

# 第二次：打开下一位老师，捕获 stack
print("第二次打开任务的堆栈：")
print(ev("""(async()=>{await loadTasks();const l=await api('/student/tasks');const t=l.find(x=>x.submitted==0);
try{await openTask(t.taskId);}catch(e){return 'STACK: '+e.stack;}
return 'no throw, answered='+(document.getElementById('answered')?document.getElementById('answered').textContent:'NULL');})()""", True))

print("\n#evalView 内容片段：")
print(ev("document.getElementById('evalView').innerHTML.length"))
print(ev("document.getElementById('evalView').innerHTML.slice(0,600)"))
ws.close(); proc.terminate()