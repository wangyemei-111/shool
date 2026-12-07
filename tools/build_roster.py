# -*- coding: utf-8 -*-
"""从真实花名册 xlsx 生成 data/roster.json（供 Spring Boot 启动时灌库）。"""
import json, os
import openpyxl

STU_XLSX = r"C:\Users\wangyemei\Desktop\副本26级学生姓名花名册.xlsx"
TEA_XLSX = r"C:\Users\wangyemei\Desktop\副本教师花名册.xlsx"
OUT = r"E:\代码\student-eval\src\main\resources\data\roster.json"

# 花名册“专业”列 -> 班级
MAJOR2CLASS = {
    "数字媒体": ("数字媒体技术", "数字媒体"),
    "计算机网络技术应用": ("计算机网络技术应用", "计算机应用"),
    "美容美体班": ("美容美体", "美容美体"),
    "新能源汽修班": ("新能源汽车运用与维修", "新能源汽车"),
}

# 课程 -> 任课教师（依据教师花名册“课程内容”）
# 同一教师在同一班教两门课的合并成一条，避免学生对同一位老师评两次
COURSES = {
    "数字媒体技术": [
        ("语文", "代砚祯"), ("数学", "温馥萌"), ("英语", "梁荣荣"),
        ("历史", "陈佳乐"), ("体育", "张锦诗"), ("礼仪", "张耀文"),
        ("安全教育", "郝思雅"), ("全媒体运营", "张宇杰"), ("摄影摄像", "刘灏琨"),
        ("信息技术", "张希璞"), ("写作", "张静"),
    ],
    "计算机网络技术应用": [
        ("语文", "张静"), ("数学", "温馥萌"), ("英语", "梁荣荣"),
        ("历史", "陈佳乐"), ("体育", "张锦诗"), ("礼仪", "张耀文"),
        ("安全教育", "郝思雅"), ("全媒体运营", "张宇杰"), ("摄影摄像", "刘灏琨"),
        ("计算机应用", "张希璞"),
    ],
    "美容美体": [
        ("语文", "代砚祯"), ("数学", "温馥萌"), ("英语", "梁荣荣"),
        ("历史", "陈佳乐"), ("体育", "张锦诗"), ("礼仪", "张耀文"),
        ("安全教育", "郝思雅"), ("全媒体运营", "张宇杰"), ("摄影摄像", "刘灏琨"),
        ("信息技术", "张希璞"), ("写作", "张静"), ("美甲", "黄金宁"),
        ("美容美体", "刘静"),
    ],
    "新能源汽车运用与维修": [
        ("语文", "代砚祯"), ("数学", "温馥萌"), ("英语", "梁荣荣"),
        ("历史", "陈佳乐"), ("体育", "张锦诗"), ("礼仪", "张耀文"),
        ("安全教育", "郝思雅"), ("全媒体运营", "张宇杰"), ("摄影摄像", "刘灏琨"),
        ("信息技术", "张希璞"), ("写作", "张静"),
        ("汽车概论/汽车电气", "孟凡铎"),
    ],
}

# ---------- 教师 ----------
teachers = []
wb = openpyxl.load_workbook(TEA_XLSX, read_only=True, data_only=True)
ws = wb.worksheets[0]
for row in ws.iter_rows(min_row=3, values_only=True):
    if not row or row[1] is None:
        continue
    name = str(row[1]).strip()
    if not name:
        continue
    teachers.append({"no": "T%02d" % (len(teachers) + 1), "name": name,
                     "courses": str(row[2] or "").strip()})
wb.close()
tea_names = {t["name"] for t in teachers}

# ---------- 学生 ----------
buckets = {}
wb = openpyxl.load_workbook(STU_XLSX, read_only=True, data_only=True)
ws = wb.worksheets[0]
for row in ws.iter_rows(min_row=3, values_only=True):
    if not row or row[0] is None:
        continue
    no = str(row[0]).strip()
    name = str(row[1]).strip() if row[1] is not None else ""
    major = str(row[2]).strip() if row[2] is not None else ""
    if not no or not name:
        continue
    if major not in MAJOR2CLASS:
        raise SystemExit("未知专业: %s (%s %s)" % (major, no, name))
    cls, _ = MAJOR2CLASS[major]
    buckets.setdefault(cls, []).append({"no": no, "name": name})
wb.close()

classes = []
for cls, major in MAJOR2CLASS.values():
    if cls not in buckets:
        continue
    courses = COURSES[cls]
    for c, t in courses:
        if t not in tea_names:
            raise SystemExit("课程 %s 的教师 %s 不在教师花名册中" % (c, t))
    classes.append({
        "name": cls, "grade": "2026", "major": major,
        "students": buckets[cls],
        "courses": [{"course": c, "teacher": t} for c, t in courses],
    })

data = {
    "term": {"name": "2026-2027学年第一学期", "start": "2026-09-01", "end": "2027-01-25"},
    "teachers": teachers,
    "classes": classes,
}

os.makedirs(os.path.dirname(OUT), exist_ok=True)
with open(OUT, "w", encoding="utf-8") as f:
    json.dump(data, f, ensure_ascii=False, indent=1)

total_stu = sum(len(c["students"]) for c in classes)
total_task = sum(len(c["courses"]) for c in classes)
print("教师 %d 人，学生 %d 人，班级 %d 个，任课关系 %d 条" % (len(teachers), total_stu, len(classes), total_task))
for c in classes:
    print("  %-22s %2d 人  %2d 门课" % (c["name"], len(c["students"]), len(c["courses"])))
print("输出:", OUT)