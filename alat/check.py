import xml.etree.ElementTree as xml
from pathlib import Path
import sys, zipfile
src = Path('app/src/main')
manifest = xml.parse(src/'AndroidManifest.xml')
attr = '{http://schemas.android.com/apk/res/android}'
assert not manifest.findall('uses-permission')
assert manifest.find("application/activity-alias") is None
a=manifest.find("application/activity")
assert a.get(attr+"name")==".Main" and a.get(attr+"enabled","true")=="true" and a.get(attr+"exported")=="true"
assert any({"android.intent.category.HOME","android.intent.category.DEFAULT"} <= {c.get(attr+"name") for c in f.findall("category")} and any(i.get(attr+"name")=="android.intent.action.MAIN" for i in f.findall("action")) for f in a.findall("intent-filter"))
for p in src.rglob('*.xml'): xml.parse(p)
if len(sys.argv)>1:
    with zipfile.ZipFile(sys.argv[1]) as z:
        assert z.testzip() is None
        d=b''.join(z.read(n) for n in z.namelist() if n.endswith('.dex'))
        assert b'Lid/litehome/launcher/Main;' in d
        assert b'WebView' not in d
        assert b'PhoneServer' not in d
        assert not any(i.startswith('assets/') for i in z.namelist())
print('LiteHome checks OK')
