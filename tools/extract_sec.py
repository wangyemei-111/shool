import zipfile, os

jar = r"E:\代码\student-eval\target\student-eval-1.0.0.jar"
out = r"C:\Temp\sec.jar"
with zipfile.ZipFile(jar) as z:
    data = z.read("BOOT-INF/lib/spring-security-crypto-6.2.4.jar")
open(out, "wb").write(data)
print(out, os.path.getsize(out))