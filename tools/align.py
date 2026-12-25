"""Aligns uncompressed files inside an APK to 4 bytes. A stand-in for zipalign: python3 tools/align.py in.apk out.apk"""
import sys
import zipfile

source, target = sys.argv[1:3]
with zipfile.ZipFile(source) as a, open(target, 'wb') as f, zipfile.ZipFile(f, 'w') as b:
    for i in a.infolist():
        z = zipfile.ZipInfo(i.filename, (2026, 1, 1, 0, 0, 0))
        z.compress_type = i.compress_type
        z.external_attr = 0o644 << 16
        if z.compress_type == zipfile.ZIP_STORED:
            z.extra = b'\0' * (-(f.tell() + 30 + len(i.filename.encode())) % 4)
        b.writestr(z, a.read(i))
