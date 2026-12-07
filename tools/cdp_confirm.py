import json, time, subprocess, urllib.request, websocket, os

EDGE = r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"
PORT = 9336
proc = subprocess.Popen([EDGE, "--headless=new", "--disable-gpu", f"--remote-debugging-port={PORT}",
                         r"--user-data-dir=C:\Temp\edgeprof4", "--no-first-run", "about:blank"])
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
send("Page.navigate", {"url": "http://127.0.0.1:8080/student-login.html"}); time.sleep(3)
ev("(async()=>{const d=await api('/auth/login','POST',{username:'26069',password:'my26069',role:1},{silent:true});saveLogin(d);return 1;})()", True)
send("Page.navigate", {"url": "http://127.0.0.1:8080/student.html"}); time.sleep(3)

print("== 首次打开（提交前）==")
print(ev("""(async()=>{const l=await api('/student/tasks');const t=l.find(x=>x.submitted==0);await openTask(t.taskId);
return {课程:t.courseName, 按钮文字:document.getElementById('submitBtn').textContent,
        按钮禁用:document.getElementById('submitBtn').disabled,
        有answered:!!document.getElementById('answered')};})()""", True))

print("== 提交之后 ==")
print(ev("""(async()=>{const inds=current.indicators;inds.forEach(i=>{const b=document.querySelector('[data-ind="'+i.id+'"] button:last-child');pick(i.id,5,b);});
pickOverall(5,document.querySelector('#overallScale button'));await submitEval();
return {按钮文字:document.getElementById('submitBtn').textContent,
        按钮禁用:document.getElementById('submitBtn').disabled,
        有answered:!!document.getElementById('answered')};})()""", True))

time.sleep(2)
print("== 打开下一位老师之后 ==")
print(ev("""(async()=>{await loadTasks();const l=await api('/student/tasks');const t=l.find(x=>x.submitted==0);
window.__t2=[];const oldToast=window.toast;window.toast=(m)=>{window.__t2.push(String(m))};
await openTask(t.taskId);
const r={下一位:t.courseName, 按钮文字:document.getElementById('submitBtn').textContent,
  按钮禁用:document.getElementById('submitBtn').disabled,
  有answered:!!document.getElementById('answered'),
  按钮html:document.getElementById('submitBtn').outerHTML,
  toast:window.__t2};
// 再点一个选项试试
const b=document.querySelector('#qArea .scale button:last-child'); if(b) b.click();
r.点选项后toast=window.__t2; r.题目渲染数=document.querySelectorAll('#qArea .q').length;
window.toast=oldToast; return r;})()""", True))

ws.close(); proc.terminate()