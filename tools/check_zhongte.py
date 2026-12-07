import json, urllib.request, urllib.error

BASE = "http://127.0.0.1:8080/api"

def call(path, method="GET", body=None, token=None):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=15) as r:
            return json.loads(r.read().decode())
    except urllib.error.HTTPError as e:
        return json.loads(e.read().decode())

def login(u):
    return call("/auth/login", "POST", {"username": u, "password": "123456"})["data"]

s = login("26001")
tasks = call("/student/tasks", token=s["token"])["data"]
print("学生 26001 待评 %d 位：" % len(tasks))
for t in tasks:
    print("   %-16s %s" % (t["courseName"], t["teacherName"]))

admin = login("admin")
ov = call("/admin/overview", token=admin["token"])["data"]
print("\n教务总览：", ov["stat"])
for c in ov["classes"]:
    print("  %-12s 学生%2d 教师%2d 已交%d 已评完%d 未评完%d" % (
        c["className"], c["studentCount"], c["teacherCount"], c["submitCount"],
        c["doneStudents"], c["pendingStudents"]))

det = call("/admin/class/%d" % ov["classes"][0]["classId"], token=admin["token"])["data"]
zt = [t for t in det["teachers"] if t["courseName"] == "中国特色社会主义"]
print("\n中特任务：", zt)
p = det["pending"][0]
print("未评学生示例：%s %s 已评%d/%d 缺 %d 位" % (p["no"], p["name"], p["done"], p["total"], len(p["missing"])))