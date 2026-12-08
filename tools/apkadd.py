# Copies an APK and adds files to it: python3 tools/apkadd.py in.apk out.apk name=path ...
# (the demo app: aapt2 makes the APK with the manifest and resources, then the
# Java code and the native libraries go in)
import shutil, sys, zipfile

src, dst, extra = sys.argv[1], sys.argv[2], sys.argv[3:]
shutil.copyfile(src, dst)
with zipfile.ZipFile(dst, 'a', zipfile.ZIP_DEFLATED) as z:
    for item in extra:
        name, path = item.split('=', 1)
        z.write(path, name)
