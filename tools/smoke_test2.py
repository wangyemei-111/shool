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

def login(u, p="123456"):
    return call("/auth/login", "POST", {"username": u, "password": p})["data"]

s = login("26001")
admin = login("admin")
ov = call("/admin/overview", token=admin["token"])["data"]

# 找别班的一个任务 id
det2 = call("/admin/class/%d" % ov["classes"][1]["classId"], token=admin["token"])["data"]
other_task = det2["teachers"][0]["taskId"]
r = call("/student/task/%d" % other_task, token=s["token"])
print("越权打开别班任务 ->", r)

# 越权提交：伪造 taskId 提交
r = call("/student/submit", "POST", {"taskId": other_task, "overall": 5,
         "scores": [{"indicatorId": 1, "score": 5}]}, token=s["token"])
print("越权提交别班任务 ->", r)

# 正常提交
tasks = call("/student/tasks", token=s["token"])["data"]
todo = [t for t in tasks if not t["submitted"]][0]
d = call("/student/task/%d" % todo["taskId"], token=s["token"])["data"]
body = {"taskId": todo["taskId"], "overall": 4,
        "tagsGood": "教学态度认真", "tagsImprove": "实践操作机会不足",
        "scores": [{"indicatorId": q["id"], "score": 5} for q in d["indicators"]],
        "answers": {"q101": "示范动作讲解清楚", "q102": "", "q103": "", "q104": ""}}
print("首次提交 ->", call("/student/submit", "POST", body, token=s["token"]))
print("重复提交 ->", call("/student/submit", "POST", body, token=s["token"]))

t = login("T09")
tt = call("/teacher/tasks", token=t["token"])["data"]
print("\n教师 %s 被评 %d 条任务:" % (t["name"], len(tt)))
for x in tt:
    print("  %-12s %-14s %2d/%2d 均分%s" % (x["className"], x["courseName"], x["validCount"], x["studentCount"], x["avgScore"]))