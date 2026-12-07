import json, time, subprocess, urllib.request, websocket, base64, os

EDGE = r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"
PORT = 9337
LOG = r"E:\代码\student-eval\logs"
proc = subprocess.Popen([EDGE, "--headless=new", "--disable-gpu", f"--remote-debugging-port={PORT}",
                         r"--user-data-dir=C:\Temp\edgeprof5", "--no-first-run", "about:blank"])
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
def shot(name, mobile=False):
    if mobile:
        send("Emulation.setDeviceMetricsOverride", {"width": 390, "height": 844, "deviceScaleFactor": 2, "mobile": True})
        time.sleep(1)
    r = send("Page.captureScreenshot", {"format": "png", "captureBeyondViewport": True})
    p = os.path.join(LOG, name)
    with open(p, "wb") as f:
        f.write(base64.b64decode(r["result"]["data"]))
    print("  screenshot ->", p)

send("Page.enable"); send("Runtime.enable")
send("Page.navigate", {"url": "http://127.0.0.1:8080/student-login.html"}); time.sleep(3)
print("student login:", ev("(async()=>{const d=await api('/auth/login','POST',{username:'26070',password:'my26070',role:1},{silent:true});saveLogin(d);return d.name;})()", True))
send("Page.navigate", {"url": "http://127.0.0.1:8080/student.html"}); time.sleep(3)

print("\n[1] 打开第一个待评任务")
print(ev("""(async()=>{const l=await api('/student/tasks');const t=l.find(x=>x.submitted==0);window.__t=t;await openTask(t.taskId);
const qs=[...document.querySelectorAll('#qArea .q .no')].map(e=>e.textContent.replace('.',''));
const cards=[...document.querySelectorAll('#evalView > .card h3, #evalView > .card > .row h3')].map(e=>e.textContent.trim());
return {课程:t.courseName, 题号:qs.join(','), 题数:qs.length,
  有无分类标题:!!document.querySelector('#qArea .card > div[style*="fafbfc"]'),
  卡片区块:cards,
  按钮文字:document.getElementById('submitBtn').textContent,
  按钮禁用:document.getElementById('submitBtn').disabled};})()""", True))
shot("v6_eval_flat.png", mobile=True)

print("\n[2] 全部打 5 分并提交")
print(ev("""(async()=>{const inds=current.indicators;inds.forEach(i=>{const b=document.querySelector('[data-ind="'+i.id+'"] button:last-child');pick(i.id,5,b);});
window.__te=[];const ot=window.toast;window.toast=(m)=>{window.__te.push(String(m));};
pickOverall(5,document.querySelector('#overallScale button'));
await submitEval();
const r={提交后toast:window.__te.slice(), 按钮文字:document.getElementById('submitBtn').textContent,
  有answered:!!document.getElementById('answered'), 按钮禁用:document.getElementById('submitBtn').disabled};
window.toast=ot;return r;})()""", True))
time.sleep(2)

print("\n[3] 打开下一位老师（原报错场景）")
print(ev("""(async()=>{await loadTasks();const l=await api('/student/tasks');const t=l.find(x=>x.submitted==0);window.__t2=t;
window.__te=[];const ot=window.toast;window.toast=(m)=>{window.__te.push(String(m));};
await openTask(t.taskId);
const b=document.querySelector('#qArea .scale button:last-child'); if(b) b.click();
const r={下一位:t.courseName, toast:window.__te.slice(), 按钮文字:document.getElementById('submitBtn').textContent,
  按钮禁用:document.getElementById('submitBtn').disabled, 有answered:!!document.getElementById('answered'),
  题目数:document.querySelectorAll('#qArea .q').length};
window.toast=ot;return r;})()""", True))
shot("v6_eval_second.png", mobile=True)

print("\n[4] 教务后台教师详情页（应无七维度块）")
ev("localStorage.clear()")
send("Page.navigate", {"url": "http://127.0.0.1:8080/admin-login.html"}); time.sleep(3)
print(ev("(async()=>{const d=await api('/auth/login','POST',{username:'admin',password:'MYzzjwc111',role:3},{silent:true});saveLogin(d);const l=await api('/admin/teachers');window.__tid=l.map(x=>x.teacherId);return l.length;})()", True))
tid = ev("window.__tid[0]")
send("Page.navigate", {"url": f"http://127.0.0.1:8080/admin-teacher.html?id={tid}"}); time.sleep(3)
print(ev("""(()=>({标题:document.getElementById('title').textContent,
  有无七维度块:document.body.innerText.includes('七个维度'),
  有无dimBox:!!document.getElementById('dimBox'),
  区块:[...document.querySelectorAll('.card h3')].map(e=>e.textContent.trim()),
  明细行:document.querySelectorAll('#recBody tr').length}))()"""))
shot("v6_admin_teacher.png")

ws.close(); proc.terminate()