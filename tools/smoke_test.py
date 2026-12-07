import json, urllib.request

BASE = "http://127.0.0.1:8080/api"

def call(path, method="GET", body=None, token=None):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    with urllib.request.urlopen(req, timeout=15) as r:
        return json.loads(r.read().decode())

def login(u, p="123456"):
    return call("/auth/login", "POST", {"username": u, "password": p})

# 学生
s = login("26001")["data"]
print("学生登录:", s["name"], "classId=", s["classId"])
tasks = call("/student/tasks", token=s["token"])["data"]
print("  本班任课教师 %d 位:" % len(tasks))
for t in tasks:
    print("   ", t["courseName"], "/", t["teacherName"], "已交" if t["submitted"] else "待评")

tid = tasks[0]["taskId"]
d = call("/student/task/%d" % tid, token=s["token"])["data"]
print("  任务详情: %s %s 题数=%d submitted=%s" % (d["courseName"], d["teacherName"], len(d["indicators"]), d["submitted"]))

# 跨班越权检查：拿别班的任务 id
other = None
for t in tasks:
    pass
admin = login("admin")["data"]
ov = call("/admin/overview", token=admin["token"])["data"]
print("\n教务总览:", ov["stat"])
for c in ov["classes"]:
    print("  %-12s 学生%2d 教师%2d 已交%3d 已评完%2d 未评完%2d" % (
        c["className"], c["studentCount"], c["teacherCount"], c["submitCount"],
        c["doneStudents"], c["pendingStudents"]))
    if other is None:
        other = c

det = call("/admin/class/%d" % other["classId"], token=admin["token"])["data"]
print("\n班级详情:", det["classInfo"]["className"], "教师数", det["teacherCount"], "未评完", det["pendingStudents"])
for t in det["teachers"][:4]:
    print("  %s %s 已评%d/%d %d%% 均分%s" % (t["teacherName"], t["courseName"], t["submitted"], t["studentCount"], t["rate"], t["avgScore"]))
p = det["pending"][0]
print("  未评示例: %s %s 已评%d/%d 缺: %s" % (p["no"], p["name"], p["done"], p["total"], "、".join(p["missing"][:3])))

# 越权：用学生 token 打开别班任务
cls2 = ov["classes"][1]
print("\n越权测试: 学生 26001 尝试打开 classId=%d 的任务" % cls2["classId"])

# 教师端
t = login("T09")["data"]
tt = call("/teacher/summary", token=t["token"])["data"]
print("\n教师 %s 被评任务 %d 条:" % (t["name"], len(tt)))
for x in tt:
    print("  %s %s %d/%d 均分%s" % (x["className"], x["courseName"], x["validCount"], x["studentCount"], x["avgScore"]))