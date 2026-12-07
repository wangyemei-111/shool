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

admin = call("/auth/login", "POST", {"username": "admin", "password": "MYzzjwc111", "role": 3})[1]["data"]["token"]

st, res = call("/admin/teachers", token=admin)
print("教师统计接口:", st, "共", len(res["data"]), "位")
for r in sorted(res["data"], key=lambda x: -(x.get("submitted") or 0))[:5]:
    print("  %-5s %-14s 班级%s 已评%s/%s 完成率%s%% 均分%s 满意度%s" % (
        r["teacherName"], r.get("courses"), r.get("classCount"), r.get("submitted"),
        r.get("needCount"), r.get("rate"), r.get("avgScore"), r.get("avgOverall")))

tid = [r["teacherId"] for r in res["data"] if r["teacherName"] == "张希璞"][0]
st, det = call("/admin/teacher/%d" % tid, token=admin)
d = det["data"]
s = d["summary"]
print("\n详情 %s: 班级%s 任务%s 已评%s/%s 完成率%s%% 均分%s 满意度%s" % (
    d["teacher"]["teacherName"], s.get("classCount"), s.get("taskCount"), s.get("submitted"),
    s.get("needCount"), s.get("rate"), s.get("avgScore"), s.get("avgOverall")))
for t in d["tasks"]:
    print("   %-12s %-8s %s/%s 均分%s 满意度%s" % (t["className"], t["courseName"], t["submitted"],
          t["needCount"], t.get("avgScore"), t.get("avgOverall")))
print("   维度:", [(x["category"], x.get("avgScore"), x["cnt"]) for x in d["dimensions"]])
print("   明细:")
for r in d["records"]:
    print("     %s %s %s %s 均分%s 满意度%s %s" % (r["no"], r["name"], r["className"],
          r["courseName"], r.get("totalScore"), r.get("overall"), str(r.get("submitTime"))[:16]))

# 教师端不应能访问该明细
tk = call("/auth/login", "POST", {"username": "T09", "password": "123456", "role": 2})[1]["data"]["token"]
print("\n教师 T09 访问教务明细接口:", call("/admin/teacher/%d" % tid, token=tk))
# 学生也不能访问
tk2 = call("/auth/login", "POST", {"username": "26001", "password": "my26001", "role": 1})[1]["data"]["token"]
print("学生 26001 访问教务明细接口:", call("/admin/teacher/%d" % tid, token=tk2))