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

s = call("/auth/login", "POST", {"username": "26001", "password": "123456"})["data"]
tasks = call("/student/tasks", token=s["token"])["data"]
t = tasks[0]
d = call("/student/task/%d" % t["taskId"], token=s["token"])["data"]
body = {"taskId": t["taskId"], "overall": 5, "tagsGood": "", "tagsImprove": "",
        "scores": [{"indicatorId": q["id"], "score": 5} for q in d["indicators"]],
        "answers": {"q101": "临时自检", "q102": "", "q103": "", "q104": ""}}
r1 = call("/student/submit", "POST", body, token=s["token"])
print("提交结果:", r1)
print("重复提交:", call("/student/submit", "POST", body, token=s["token"]))
tasks2 = call("/student/tasks", token=s["token"])["data"]
print("该生已交任务数:", sum(1 for x in tasks2 if x["submitted"]))