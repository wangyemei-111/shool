import json, time, subprocess, urllib.request, websocket

EDGE = r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"
import os
if not os.path.exists(EDGE):
    EDGE = r"C:\Program Files\Microsoft\Edge\Application\msedge.exe"

PORT = 9333
proc = subprocess.Popen([EDGE, "--headless=new", "--disable-gpu", f"--remote-debugging-port={PORT}",
                         r"--user-data-dir=C:\Temp\edgeprof", "--no-first-run", "about:blank"])
time.sleep(6)

def targets():
    with urllib.request.urlopen(f"http://127.0.0.1:{PORT}/json/list", timeout=5) as r:
        return json.loads(r.read().decode())

ws_url = [t for t in targets() if t["type"] == "page"][0]["webSocketDebuggerUrl"]
ws = websocket.create_connection(ws_url, timeout=30)
mid = 0
events = []

def send(method, params=None):
    global mid
    mid += 1
    ws.send(json.dumps({"id": mid, "method": method, "params": params or {}}))
    while True:
        msg = json.loads(ws.recv())
        if msg.get("id") == mid:
            return msg
        events.append(msg)

def ev(expr, await_promise=False):
    r = send("Runtime.evaluate", {"expression": expr, "returnByValue": True,
                                  "awaitPromise": await_promise})
    res = r.get("result", {})
    if "exceptionDetails" in res:
        return {"error": res["exceptionDetails"].get("exception", {}).get("description")}
    return res.get("result", {}).get("value")

send("Page.enable"); send("Runtime.enable"); send("Log.enable")

send("Page.navigate", {"url": "http://127.0.0.1:8080/student-login.html"})
time.sleep(2)

print("登录:", ev("""(async()=>{const d=await api('/auth/login','POST',{username:'26067',password:'my26067',role:1},{silent:true});saveLogin(d);return d.name;})()""", True))

send("Page.navigate", {"url": "http://127.0.0.1:8080/student.html"})
time.sleep(3)

print("任务数:", ev("(async()=>{const l=await api('/student/tasks');window.__tasks=l.map(t=>({id:t.taskId,name:t.courseName,teacher:t.teacherName,submitted:t.submitted}));return window.__tasks.length;})()", True))
print("任务:", ev("window.__tasks"))
print("已提交的:", [t for t in (ev("window.__tasks") or []) if t["submitted"] > 0])

# 记录 toast 与未捕获错误
ev("window.__toasts=[];window.toast=(m)=>{window.__toasts.push(String(m))};window.__errs=[];window.addEventListener('error',e=>window.__errs.push(String(e.message)))")

print("\n打开第一个待评任务...")
print(ev("(async()=>{const t=window.__tasks.find(x=>x.submitted==0);await openTask(t.id);return document.getElementById('evCourse').textContent+' / '+document.getElementById('evTeacher').textContent;})()", True))

print("作答 20 题 + 总体满意度:")
print(ev("""(()=>{const inds=current.indicators;inds.forEach(i=>{const b=document.querySelector('[data-ind="'+i.id+'"] button:last-child');pick(i.id,5,b);});pickOverall(5,document.querySelector('#overallScale button'));return document.getElementById('answered').textContent;})()"""))

print("提交:", ev("(async()=>{await submitEval();return 'done';})()", True))
time.sleep(2)
print("toast:", ev("window.__toasts"))

print("\n再打开下一个待评任务...")
print(ev("(async()=>{await loadTasks();const t=window.__tasks2=await api('/student/tasks');const nx=t.find(x=>x.submitted==0);if(!nx)return '没有待评任务';await openTask(nx.taskId);return 'opened '+nx.courseName+'/'+nx.teacherName;})()", True))
time.sleep(1)
print("toast:", ev("window.__toasts"))
print("errs:", ev("window.__errs"))
print("页面状态: head=", ev("document.getElementById('evCourse').textContent"),
      "| answered=", ev("document.getElementById('answered') ? document.getElementById('answered').textContent : '(元素不存在)'"))

logs = [e for e in events if e.get("method") in ("Runtime.exceptionThrown", "Log.entryAdded")]
print("\n浏览器异常事件:", len(logs))
for e in logs[:10]:
    print("  ", json.dumps(e, ensure_ascii=False)[:400])

ws.close()
proc.terminate()