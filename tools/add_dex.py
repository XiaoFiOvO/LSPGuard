import os
import sys
import zipfile

apk = sys.argv[1]
dex = sys.argv[2]
xposed_init = sys.argv[3]

with zipfile.ZipFile(apk, "a", zipfile.ZIP_DEFLATED) as archive:
    names = set(archive.namelist())
    if "classes.dex" not in names:
        archive.write(dex, "classes.dex")
    if "assets/xposed_init" not in names:
        archive.write(xposed_init, "assets/xposed_init")

print("packed", apk)
