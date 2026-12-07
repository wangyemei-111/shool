import openpyxl, sys

files = [
    r"C:\Users\wangyemei\Desktop\副本26级学生姓名花名册.xlsx",
    r"C:\Users\wangyemei\Desktop\副本教师花名册.xlsx",
]

for f in files:
    print("=" * 70)
    print("FILE:", f)
    wb = openpyxl.load_workbook(f, read_only=True, data_only=True)
    for ws in wb.worksheets:
        ws.reset_dimensions()
        print("-- SHEET:", ws.title, "state=", ws.sheet_state)
        for i, row in enumerate(ws.iter_rows(values_only=True), start=1):
            vals = ["" if v is None else str(v).strip() for v in row]
            while vals and vals[-1] == "":
                vals.pop()
            if not vals:
                continue
            print(i, "|".join(vals))
            if i > 400:
                print("... truncated")
                break
    wb.close()