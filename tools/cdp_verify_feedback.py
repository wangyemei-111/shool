import json, time, subprocess, urllib.request, websocket, base64
EDGE = r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"
PORT = 9340
proc = subprocess.Popen([EDGE, "--headless=new", "--disable-gpu", f"--remote-debugging-port={PORT}",
                         r"--user-data-dir=C:\Temp\edgeprof8", "--no-first-run", "about:blank"])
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
def shot(name, w=1280, h=900):
    send("Emulation.setDeviceMetricsOverride", {"width": w, "height": h, "deviceScaleFactor": 1, "mobile": False})
    time.sleep(1)
    r = send("Page.captureScreenshot", {"format": "png", "captureBeyondViewport": True})
    with open(r"E:\代码\student-eval\logs" + "\\" + name, "wb") as f:
        f.write(base64.b64decode(r["result"]["data"]))
    print("  shot ->", name)

send("Page.enable"); send("Runtime.enable")

# 1. 学生 26071 提交一份带标签和文字的评价（语文/代砚祯 task 35）
send("Page.navigate", {"url": "http://127.0.0.1:8080/student-login.html"}); time.sleep(3)
print("login 26071:", ev("(async()=>{const d=await api('/auth/login','POST',{username:'26071',password:'my26071',role:1},{silent:true});saveLogin(d);return d.name;})()", True))
print("submit:", ev("""(async()=>{const l=await api('/student/tasks');const t=l.find(x=>x.courseName==='语文');
const d=await api('/student/task/'+t.taskId);
const body={taskId:t.taskId,overall:4,tagsGood:'教学态度认真,实践指导到位,尊重关爱学生',
 tagsImprove:'实践操作机会不足,教学进度过快或过慢',
 scores:d.indicators.map(i=>({indicatorId:i.id,score:4})),
 answers:{q101:'讲拆装时先示范一遍再让我们自己动手，错了会当场纠正。',q102:'实操工位太少，六个人一组轮着上手，建议多开两组。',
          q103:'电路图符号记不住，课后没有图纸可以对着练。',q104:'希望实训室晚自习也能开放。'}};
await api('/student/submit','POST',body,{silent:true});return 'ok';})()""", True))

# 2. 教务详情页：展开有文字的那一行
send("Page.navigate", {"url": "http://127.0.0.1:8080/admin-login.html"}); time.sleep(3)
print("admin login:", ev("(async()=>{const d=await api('/auth/login','POST',{username:'admin',password:'MYzzjwc111',role:3},{silent:true});saveLogin(d);return d.name;})()", True))
send("Page.navigate", {"url": "http://127.0.0.1:8080/admin-teacher.html?id=12"}); time.sleep(3)
print("展开 26071 那行:", ev("""(()=>{
const rows=[...document.querySelectorAll('#recBody tr.rec')];
const target=rows.find(r=>r.textContent.includes('26071'));
if(!target) return 'not found';
target.click();
const id=[...document.querySelectorAll('#recBody tr.rec-more')].find(t=>!t.hidden);
return {行数:rows.length, 展开后文本:id? id.innerText.replace(/\\s+/g,' ').slice(0,220):'none'};})()"""))
shot("v8_admin_expand.png")
print("接口字段:", ev("(async()=>{const d=await api('/admin/teacher/12');const r=(d.records||[]).find(x=>x.no==='26071');return {tags:r.tagsGood, answers:r.answers};})()", True))

# 3. 教师端匿名文字评价
send("Page.navigate", {"url": "http://127.0.0.1:8080/teacher-login.html"}); time.sleep(3)
print("teacher login:", ev("(async()=>{const d=await api('/auth/login','POST',{username:'T11',password:'123456',role:2},{silent:true});saveLogin(d);return d.name;})()", True))
send("Page.navigate", {"url": "http://127.0.0.1:8080/teacher.html"}); time.sleep(3)
print("点开任务:", ev("""(async()=>{const cards=[...document.querySelectorAll('#taskList .card')];
const c=cards.find(x=>x.textContent.includes('语文'));if(!c)return 'no card';c.click();await new Promise(r=>setTimeout(r,1200));
const fb=document.getElementById('dFeedback');
return {卡片数:cards.length, 反馈文字:fb.innerText.replace(/\\s+/g,' ').slice(0,260),
  含学号:fb.innerText.includes('26071')||fb.innerText.includes('代砚祯')};})()""", True))
shot("v8_teacher_feedback.png")
print("教师接口是否含身份:", ev("""(async()=>{const l=await api('/teacher/tasks');const t=l.find(x=>x.courseName==='语文');
const fb=await api('/teacher/task/'+t.taskId+'/feedback');const one=fb[fb.length-1];
return {份数:fb.length, 字段:Object.keys(one)};})()""", True))

ws.close(); proc.terminate()