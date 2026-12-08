# 学生评教系统（v1.2 真实花名册版）

面向铭扬中专学校 2026—2027 学年第一学期评教：学生用手机匿名给**本班任课教师**打分，教师看自己的汇总，教务按班级看参评进度并能查未评学生的学号姓名。指标对应《中职学校学生学期末对所在班级任课教师教学情况的问卷调查》（20 题 + 总体满意度 + 两组多选 + 4 道开放题）。

## 技术栈

| 层 | 选型 |
|---|---|


## 数据来源（真实）

- 学生：`副本26级学生姓名花名册.xlsx`，93 人，学号 26001~26093，按“专业”列分 4 个班
- 教师：`副本教师花名册.xlsx`，14 人，账号 T01~T14
- 任课关系：课程表照片的 4 个专业块 × 教师花名册“课程内容”列
- 生成脚本：`tools/build_roster.py` → `src/main/resources/data/roster.json`（花名册变了就重跑脚本 + 重建库）

| 班级 | 人数 | 任课教师数 |
|---|---|---|


合计 46 条任课关系 → 46 个评价任务。**当前为全员未评状态（0 条评价记录）**，等真实评教开始自然累积；需要演示数据时把 `DataLoader.seedSubmissions` 打开重灌即可。

## 课程—教师对照

| 课程 | 教师 | 说明 |

## 账号与登录

登录入口分三套，互不通用（在错误入口输入会提示“该账号不是 XX 账号”）：

| 身份 | 入口 | 账号 | 初始密码 |


- 访问根路径 `/` 直接进学生登录页；教师、教务在登录卡片下方点“教师登录 / 教务登录”切换，三张页面底部都带互相切换的链接，学生页保留 `my + 学号` 提示，教师与教务页不写任何密码提示。
- **单设备登录**：同一账号只能有一处在线。换设备登录后，先登录那台的下一个请求会被拦，返回“你的账号已在其他设备登录”并跳回登录页；主动退出后再用旧 token 访问提示“登录已失效，请重新登录”。
- 教师、学生的登录态分别存 `localStorage`（`eval.token.1/2/3`），但**一个浏览器同时只保留一个身份**：登录新身份时，旧身份的本地态自动清掉，并用旧 token 调一次 `/auth/logout` 让服务端会话失效。若要在同一台电脑同时看学生和教师，请用两个浏览器或一个无痕窗口。
- 会话校验依赖 `sys_user.session_id`；教务若在库里手动把某账号 `session_id` 置空，该账号会被强制下线（应用启动后重启才与内存缓存完全一致）。

## 运行

1. 数据库（未注册系统服务，重启电脑后需手动起）：
   `E:\dev\mysql\bin\mysqld.exe --defaults-file=E:\dev\mysql\my.ini`
2. 双击 `启动项目.bat`；停止用 `停止项目.bat`（按 8080 端口杀进程）
3. 电脑访问 `http://localhost:8080`；手机同 Wi-Fi 访问 `http://192.168.1.184:8080`
4. 重建数据：`mysql -uroot -pRoot@123456 -h127.0.0.1 --protocol=TCP < sql/init.sql` 后重启（空库时自动灌数，评价记录默认全空；要演示数据加 `-Deval.seedDemo=true` 启动）

## 权限与流程

- 学生只能看到并评价**本班**任课教师：任务列表按班级过滤，详情与提交接口都校验 `task.class_id` 与学生班级一致，越权返回“只能评价本班的任课教师”
- 一个任务一份评价，`eval_submit_log` 唯一索引 `(task_id, student_id)` 判重，重复提交直接拦掉
- 教师端只出均分与按题均分，不显示学生信息；样本不足 5 份不显示均分
- 教务端：`admin.html` 按班级列出参评情况，点进 `admin-class.html` 看每位教师进度 + 未评完学生的学号、姓名、缺哪几位老师

## 接口

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | /api/auth/login | 登录，body `{username,password,role}`，role 1学生 2教师 3教务 |
| POST | /api/auth/logout | 退出，清当前会话 |
| GET | /api/student/tasks | 本班待评教师 |
| GET | /api/student/task/{id} | 题目详情（校验班级） |
| POST | /api/student/submit | 提交评价 |
| GET | /api/teacher/tasks | 我的被评汇总 |
| GET | /api/teacher/task/{id}/indicators | 按题均分 |
| GET | /api/teacher/task/{id}/feedback | 匿名文字评价：总体满意度、多选标签、4 道开放题原文（不含学生身份） |
| GET | /api/admin/overview | 班级列表 + 已评完/未评完人数 |
| GET | /api/admin/class/{id} | 班级详情：教师进度 + 未评学生名单 |
| GET | /api/admin/teachers | 全体教师被评统计（跨班任教合并为一行） |
| GET | /api/admin/teacher/{id} | 单个教师：按班级/课程的分数构成、逐条学生评价（含多选标签与开放题原文，可展开） |

> 逐条评价明细（学号 + 姓名 + 分数）只挂在 `/api/admin/**` 下，教师与学生 token 访问会返回 403。教师端 `/api/teacher/**` 只有均分和按题均分，不含任何学生身份信息。

## 目录

```
E:\代码\student-eval
├─ sql\init.sql                     建表脚本
├─ tools\build_roster.py            花名册 → roster.json
├─ tools\{dump_xlsx,crop_schedule,smoke_test2}.py   取数、课表切图、接口自测
├─ src\main\resources\data\roster.json   真实数据
├─ src\main\resources\static\       index / student / teacher / admin / admin-class
├─ 启动项目.bat  停止项目.bat
```

## 下一步

1. 正式开评前确认任务起止时间（现为 2026-12-01 ~ 2027-01-20）
2. 教务端加花名册导入与任务开关（现在靠脚本 + 重建库）
3. 结果导出 Excel、按维度雷达图
4. 正式上线前套 Nginx + HTTPS，别把 8080 直接暴露到公网
