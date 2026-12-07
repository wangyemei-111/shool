import json, urllib.request, urllib.error

BASE = "http://127.0.0.1:8080/api"

def call(path, method="GET", body=None, token=None):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=20) as r:
            return r.status, json.loads(r.read().decode())
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read().decode())

def login(u, p, role):
    return call("/auth/login", "POST", {"username": u, "password": p, "role": role})[1]["data"]["token"]

TARGET = "张希璞"

def student_flow(no, score, overall):
    tk = login(no, "my" + no, 1)
    _, tasks = call("/student/tasks", token=tk)
    hit = [t for t in tasks["data"] if t.get("teacherName") == TARGET or t.get("teacher") == TARGET]
    if not hit:
        print(no, "没有该教师的课")
        return None
    task = hit[0]
    _, det = call("/student/task/%d" % task["taskId"], token=tk)
    inds = det["data"]["indicators"]
    payload = {
        "taskId": task["taskId"],
        "scores": [{"indicatorId": i["id"], "score": score} for i in inds],
        "overall": overall,
        "tagsGood": "讲解清楚",
        "tagsImprove": "作业量偏多",
        "answers": {"101": "讲得细", "104": "多练一点"}
    }
    st, res = call("/student/submit", "POST", payload, tk)
    print(no, task.get("courseName"), "->", st, res.get("msg"))
    return task["taskId"]

# 数字媒体技术 26001 起、新能源汽车 26066 起（按库中顺序取前三）
pairs = [("26001", 5, 5), ("26002", 4, 4), ("26003", 5, 4),
         ("26066", 3, 3), ("26067", 4, 3), ("26068", 2, 2)]
ok = 0
for no, s, o in pairs:
    if student_flow(no, s, o):
        ok += 1
print("成功提交", ok, "份")

admin = login("admin", "MYzzjwc111", 3)
st, res = call("/admin/teachers", token=admin)
print("\n教师统计接口:", st, "行数", len(res.get("data") or []))
for r in res["data"][:6]:
    print("  ", r["teacherName"], r.get("courses"), "班级", r.get("classCount"), "已评", r.get("submitted"), "/", r.get("needCount"), "均分", r.get("avgScore"), "满意度", r.get("avgOverall"))

tid = [r["teacherId"] for r in res["data"] if r["teacherName"] == TARGET][0]
st, det = call("/admin/teacher/%d" % tid, token=admin)
d = det["data"]
print("\n教师详情:", st, d["teacher"]["teacherName"])
print("  汇总:", {k: d["summary"][k] for k in ("classCount", "taskCount", "submitted", "needCount", "avgScore", "avgOverall", "rate")})
for t in d["tasks"]:
    print("  ", t["className"], t["courseName"], t["submitted"], "/", t["needCount"], "均分", t["avgScore"], "满意度", t["avgOverall"])
print("  维度:", [(x["category"], str(x["avgScore"])) for x in d["dimensions"]])
print("  明细前 5:")
for r in d["records"][:5]:
    print("   ", r["no"], r["name"], r["className"], r["courseName"], r["totalScore"], r["overall"], r["submitTime"])