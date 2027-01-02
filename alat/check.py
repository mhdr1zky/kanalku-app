import xml.etree.ElementTree as xml
from pathlib import Path
import sys, zipfile
src = Path('app/src/main')
manifest = xml.parse(src/'AndroidManifest.xml')
attr = '{http://schemas.android.com/apk/res/android}'
assert not manifest.findall('uses-permission')
alias = manifest.find('application/activity-alias')
assert alias.get(attr+'enabled')=='false'
assert alias.get(attr+'targetActivity')=='.Main'
assert manifest.find('application/activity').get(attr+'exported')=='true'
assert any(c.get(attr+'name')=='android.intent.category.HOME' for c in alias.iter('category'))
for p in src.rglob('*.xml'): xml.parse(p)
if len(sys.argv)>1:
    with zipfile.ZipFile(sys.argv[1]) as z:
        assert z.testzip() is None
        d=z.read('classes.dex')
        assert b'Lid/litehome/tv/Main;' in d
        assert b'WebView' not in d
        assert b'PhoneServer' not in d
        assert not any(i.startswith('assets/') for i in z.namelist())
print('LiteHome checks OK')
