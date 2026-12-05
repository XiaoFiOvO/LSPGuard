import sys
import zipfile

apk = sys.argv[1]
dex = sys.argv[2]

with zipfile.ZipFile(apk, "a", zipfile.ZIP_DEFLATED) as archive:
    if "classes.dex" not in archive.namelist():
        archive.write(dex, "classes.dex")

print("packed", apk)
