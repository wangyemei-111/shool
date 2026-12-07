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
            return r.status, json.loads(r.read().decode())
    except urllib.error.HTTPError as e:
        try:
            return e.code, json.loads(e.read().decode())
        except Exception:
            return e.code, {}

def login(u, p, role):
    return call("/auth/login", "POST", {"username": u, "password": p, "role": role})

print("1 学生错密码:", login("26001", "123456", 1))
print("2 学生正确密码:", login("26001", "my26001", 1)[1].get("msg"), login("26001", "my26001", 1)[1]["data"]["name"])
print("3 学生账号走教师页:", login("26001", "my26001", 2))
print("4 教师登录:", login("T01", "123456", 2)[1].get("data", {}).get("name"))
print("5 教务登录:", login("admin", "MYzzjwc111", 3)[1].get("data", {}).get("name"))
print("6 教务旧密码:", login("admin", "123456", 3))

# 单设备登录
_, a = login("26001", "my26001", 1)
ta = a["data"]["token"]
_, b = login("26001", "my26001", 1)
tb = b["data"]["token"]
print("\n7 A 设备取任务:", call("/student/tasks", token=ta))
print("8 B 设备取任务:", call("/student/tasks", token=tb)[0])
print("9 学生 token 调教务接口:", call("/admin/overview", token=tb))

# 退出
print("\n10 退出登录:", call("/auth/logout", "POST", None, token=tb))
print("11 退出后再取任务:", call("/student/tasks", token=tb))