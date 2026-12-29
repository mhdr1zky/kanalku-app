#!/usr/bin/env python3
"""Mencoba update dari dalam aplikasi di emulator Android, dengan tombol remote seperti pengguna.

Butuh: emulator yang sudah menyala, build/update/KanalKu-1.{1,2,3}.apk dari alat/apk_uji_update.sh,
dan pip install websocket-client.

Urutannya: pasang 1.1, pilih kanal, buat PIN, ganti tema dan waktu, buka Update, unduh 1.2 (sekali terputus,
lalu diulang), pasang lewat pemasang Android, lalu pastikan versinya naik dan semua pengaturan tetap ada.
Setelah itu 1.3 dikirim lewat halaman HP, dan unduhan dari GitHub yang sebenarnya dicoba juga.
"""
import hashlib, http.server, json, os, re, subprocess, sys, threading, time, urllib.request
import xml.etree.ElementTree as ET
import websocket

P, DIR, PORT = 'com.layaranak.tv', 'build/update', 8123
LAYAR = os.path.join(DIR, 'layar'); os.makedirs(LAYAR, exist_ok=True)
gagal, nomor = [], [0]


def adb(*a, t=90):
    r = subprocess.run(['adb', *a], capture_output=True, timeout=t)
    return (r.stdout + r.stderr).decode(errors='replace').replace('\r', '').strip()


def sh(*a, **k): return adb('shell', *a, **k)


def ok(x, n):
    print(('ok ' if x else 'GAGAL ') + n, flush=True)
    if not x: gagal.append(n)
    return x


def potret(n):
    nomor[0] += 1
    try:
        sh('screencap', '-p', '/data/local/tmp/l.png'); adb('pull', '/data/local/tmp/l.png', '%s/%02d_%s.png' % (LAYAR, nomor[0], n))
    except subprocess.TimeoutExpired: pass


# ---- Server pengganti GitHub: mengalihkan seperti rilis GitHub, dan memutus unduhan pertama di tengah jalan ----
isi = {v: open('%s/KanalKu-%s.apk' % (DIR, v), 'rb').read() for v in ('1.2', '1.3')}
sidik = {v: hashlib.sha256(b).hexdigest() for v, b in isi.items()}
kabar = {'status': 'aktif', 'terbaru': None, 'minimal': None, 'cari': {'luas': False, 'batas': 3}, 'threads': '', 'kabar': []}
minta, putus = [], [True]


def tawarkan(kode, nama, url, sha):
    kabar['terbaru'] = dict(kode=kode, nama=nama, apk=url, sha256=sha, persen=100, isi=['Contoh isi pertama', 'Contoh isi kedua'])


class Server(http.server.BaseHTTPRequestHandler):
    def log_message(self, *a): pass

    def do_GET(self):
        u = self.path.split('?')[0]; minta.append(u)
        if u == '/kabar.json':
            b = json.dumps(kabar).encode()
            self.send_response(200); self.send_header('Access-Control-Allow-Origin', '*'); self.send_header('Content-Length', str(len(b))); self.end_headers(); self.wfile.write(b)
        elif u.endswith('/KanalKu-1.2.apk'):
            self.send_response(302); self.send_header('Location', '/aset/1.2.apk'); self.send_header('Content-Length', '0'); self.end_headers()
        elif u == '/aset/1.2.apk':
            b = isi['1.2']; self.send_response(200); self.send_header('Content-Length', str(len(b))); self.end_headers()
            if putus: putus.clear(); self.wfile.write(b[:len(b) * 2 // 5]); self.wfile.flush(); time.sleep(1); self.connection.close(); return
            for i in range(0, len(b), 65536): self.wfile.write(b[i:i + 65536]); time.sleep(.05)
        else:
            self.send_response(404); self.send_header('Content-Length', '0'); self.end_headers()


# ---- Aplikasinya: keadaan dibaca lewat DevTools, semua tindakan memakai tombol sungguhan ----
ws = [None]


def pid():
    for l in sh('ps').split('\n') + sh('ps -A').split('\n'):
        k = l.split()
        if len(k) > 2 and k[-1] == P: return k[1]
    return ''


def sambung(batas=60):
    akhir = time.time() + batas
    while time.time() < akhir:
        try:
            n = pid()
            if n:
                adb('forward', 'tcp:9222', 'localabstract:webview_devtools_remote_' + n)
                l = [x for x in json.load(urllib.request.urlopen('http://127.0.0.1:9222/json', timeout=5)) if x.get('type', 'page') == 'page']
                ws[0] = websocket.create_connection(l[0]['webSocketDebuggerUrl'], timeout=20, suppress_origin=True)
                if ev('!!(window.App&&document.querySelector(".s"))'): return True
        except Exception as e: terakhir = e
        time.sleep(1)
    print('tidak tersambung', locals().get('terakhir')); return False


def ev(js):
    for i in (0, 1):
        try:
            ws[0].send(json.dumps({'id': 1, 'method': 'Runtime.evaluate', 'params': {'expression': js, 'returnByValue': True}}))
            while True:
                r = json.loads(ws[0].recv())
                if r.get('id') == 1: return r['result'].get('result', {}).get('value')
        except Exception:
            if i or not sambung(20): return None


layar = lambda: ev("(document.querySelector('.s.on')||{}).id")
fokus = lambda: ev("(document.querySelector('.f')||{}).textContent") or ''
teks = lambda q: ev("(document.querySelector(%s)||{}).innerText||''" % json.dumps(q)) or ''


def tunggu(f, batas=30, n=''):
    akhir = time.time() + batas
    while time.time() < akhir:
        if f(): return True
        time.sleep(.4)
    if n: print('  belum:', n, '| layar', layar(), '| fokus', fokus()[:60])
    return False


TOMBOL = dict(up=19, down=20, left=21, right=22, ok=23, back=4)


def tekan(*a):
    for x in a: sh('input', 'keyevent', str(TOMBOL[x] if x in TOMBOL else 7 + int(x))); time.sleep(.25)


def ke(q, batas=45):
    """Berjalan dengan panah sampai fokus ada di elemen itu."""
    lama = None
    for _ in range(batas):
        r = ev("(function(){var f=document.querySelector('.f'),t=document.querySelector(%s);if(!f||!t)return 'tidak ada';if(f===t)return 'ok';var a=f.getBoundingClientRect(),b=t.getBoundingClientRect();return [b.left+b.width/2-a.left-a.width/2,b.top+b.height/2-a.top-a.height/2,a.height,f.textContent]})()" % json.dumps(q))
        if r == 'ok': return True
        if not isinstance(r, list): time.sleep(.5); continue
        dx, dy, t, n = r
        tegak = abs(dy) > max(20, t * .45)
        if (dx, dy) == lama: tegak = not tegak  # mentok: coba arah lain
        lama = (dx, dy)
        tekan(('down' if dy > 0 else 'up') if tegak else ('right' if dx > 0 else 'left'))
    return False


def versi():
    m = re.search(r'versionCode=(\d+)', sh('dumpsys', 'package', P)); return int(m.group(1)) if m else 0


# ---- Layar Android di luar aplikasi: pemasang dan izinnya ----
def simpul():
    sh('uiautomator', 'dump', '/data/local/tmp/ui.xml'); x = sh('cat', '/data/local/tmp/ui.xml'); r = []
    try: pohon = ET.fromstring(x[x.index('<?xml'):])
    except Exception: return r
    for n in pohon.iter('node'):
        b = list(map(int, re.findall(r'-?\d+', n.get('bounds', '')))) or [0, 0, 0, 0]
        r.append(dict(t=(n.get('text') or n.get('content-desc') or '').strip(), p=n.get('package'), x=(b[0] + b[2]) // 2, y=(b[1] + b[3]) // 2, c=n.get('checkable') == 'true', on=n.get('checked') == 'true', e=n.get('enabled') == 'true', k=n.get('class', '')))
    return r


def sentuh(n): sh('input', 'tap', str(n['x']), str(n['y'])); time.sleep(1.5)


def pasang(kode, batas=240):
    """Mengikuti pemasang Android sampai versinya naik. Mengembalikan langkah yang dilalui."""
    akhir, langkah, kosong = time.time() + batas, [], 0
    while time.time() < akhir:
        if versi() == kode: return langkah
        L = simpul(); T = [n for n in L if n['t']]
        def ada(p): return next((n for n in T if re.fullmatch(p, n['t'], re.I)), None)
        semua = ' | '.join(n['t'] for n in T)
        print('  layar Android:', semua[:260], flush=True)
        saklar = [n for n in L if n['c'] and not n['on'] and re.search('Switch|CheckBox|Toggle', n['k'])]
        if ada('Settings') and re.search('unknown|not allowed|isn.t allowed|blocked|security', semua, re.I):
            potret('izin_diminta'); sentuh(ada('Settings')); langkah.append('minta izin')
        elif ada('Allow from this source|Allow app installs') and saklar:
            potret('izin_pengaturan'); sentuh(saklar[0]); time.sleep(1); potret('izin_diberikan'); sh('input', 'keyevent', '4'); time.sleep(2); langkah.append('izin diberikan')
        elif 'tv.settings' in ' '.join(str(n['p']) for n in L) and ada('KanalKu'):
            potret('izin_pengaturan'); sentuh(ada('KanalKu')); time.sleep(1); potret('izin_diberikan'); sh('input', 'keyevent', '4'); time.sleep(2); langkah.append('izin diberikan')
        elif ada('INSTALL|Install|UPDATE|Update|Install anyway|INSTALL ANYWAY|Continue|CONTINUE'):
            potret('pemasang'); sentuh(ada('INSTALL|Install|UPDATE|Update|Install anyway|INSTALL ANYWAY|Continue|CONTINUE')); langkah.append('pasang')
        elif ada('Next|NEXT'): sentuh(ada('Next|NEXT'))
        elif ada("Don.t send|DON.T SEND|No thanks|NO THANKS|More details"): sentuh(ada("Don.t send|DON.T SEND|No thanks|NO THANKS|More details"))
        elif re.search('isn.t responding|keeps stopping|has stopped', semua): (sentuh(ada('Wait|WAIT|Close app|OK')) if ada('Wait|WAIT|Close app|OK') else None)
        else:
            kosong += 1
            if kosong == 6: potret('menunggu')
        time.sleep(1.5)
    potret('tidak_terpasang'); return langkah + ['WAKTU HABIS']


def buka():
    sh('am', 'start', '-n', P + '/.MainActivity')
    return sambung() and tunggu(lambda: layar() not in (None, '', 'buka'), 40, 'aplikasi terbuka')


def masuk_menu():
    ok(ke('#home .pk'), 'tombol Orang tua tercapai dengan panah'); tekan('ok'); tunggu(lambda: layar() == 'pin', 10, 'PIN'); tekan(*'1234')
    return ok(tunggu(lambda: layar() == 'parent', 15, 'menu'), 'menu orang tua terbuka dengan PIN 1234')


def main():
    sdk = int(sh('getprop', 'ro.build.version.sdk') or 0); print('Android', sh('getprop', 'ro.build.version.release'), 'API', sdk, sh('getprop', 'ro.product.model'))
    print('WebView', re.findall(r'(?:Current WebView package|versionName)[^\n]*', sh('dumpsys', 'webviewupdate') + '\n' + sh('dumpsys', 'package', 'com.android.webview') + '\n' + sh('dumpsys', 'package', 'com.google.android.webview'))[:3])
    s = http.server.ThreadingHTTPServer(('0.0.0.0', PORT), Server); threading.Thread(target=s.serve_forever, daemon=True).start()
    sh('settings', 'put', 'global', 'window_animation_scale', '0'); sh('settings', 'put', 'system', 'screen_off_timeout', '1800000')
    adb('uninstall', P); print(adb('install', DIR + '/KanalKu-1.1.apk', t=240)); ok(versi() == 31, '1.1 terpasang')

    # Pertama dibuka
    if not ok(buka(), 'aplikasi terbuka'): potret('tidak_terbuka'); print(adb('logcat', '-d', '-t', '300')[-6000:]); return
    print('WebView', ev('navigator.userAgent')); ok(layar() == 'awal', 'layar persetujuan'); potret('persetujuan'); tekan('ok')
    ok(tunggu(lambda: layar() == 'pin', 10, 'pin'), 'membuat PIN'); tekan(*'12341234'); ok(tunggu(lambda: layar() == 'edit', 15, 'edit'), 'memilih kanal')
    ok(ke('[data-f=semua]'), 'Pilih semua tercapai'); tekan('ok'); ok(ke('[data-f=selesai]'), 'Selesai tercapai'); tekan('ok'); ok(tunggu(lambda: layar() == 'home', 10, 'home'), 'halaman utama'); potret('halaman_utama')

    # Pengaturan yang harus tetap ada sesudah update
    masuk_menu(); ok(ke('[data-f=limit][data-a="120"]'), '2 jam tercapai'); tekan('ok'); ok(ke('[data-f=tema]'), 'Tampilan tercapai'); tekan('ok'); tunggu(lambda: layar() == 'tema', 5); tekan('right', 'ok', 'back')
    ok(tunggu(lambda: layar() == 'parent', 5) and ev("document.getElementById('app').className.indexOf('bunga')>=0"), 'tema Taman bunga dipilih')
    ok(teks('#uu') == 'Versi 1.1', 'ubin Update: ' + teks('#uu')); ok(ke('[data-f=versi]'), 'ubin Update tercapai dengan panah'); tekan('ok')
    ok(tunggu(lambda: 'sudah versi terbaru' in teks('#vbx'), 25, 'periksa versi'), 'belum ada versi baru: ' + teks('#vbx h1')); potret('sudah_terbaru')

    # 1.2 terbit
    tawarkan(32, '1.2', 'http://10.0.2.2:%d/triresal/kanalku-app/releases/download/v1.2/KanalKu-1.2.apk' % PORT, sidik['1.2'])
    tekan('back'); tunggu(lambda: layar() == 'parent', 5); ke('[data-f=versi]'); tekan('ok'); ok(tunggu(lambda: 'Versi 1.2 sudah ada' in teks('#vbx'), 25, 'versi baru'), 'versi 1.2 ditemukan'); potret('versi_baru')
    ok(fokus() == 'Perbarui', 'fokus di Perbarui'); tekan('ok'); ok(tunggu(lambda: 'Belum berhasil' in teks('#vbx'), 60, 'putus'), 'unduhan terputus dijelaskan'); potret('terputus')
    ok(fokus() == 'Coba lagi', 'fokus di Coba lagi'); tekan('ok'); ok(tunggu(lambda: 'siap dipasang' in teks('#vbx') or versi() == 32, 90, 'unduh'), 'unduhan ulang selesai dan sidiknya cocok')
    l = pasang(32); print('  langkah:', l); ok(versi() == 32, 'update 1.1 ke 1.2 terpasang dari dalam aplikasi'); time.sleep(2); potret('terpasang')

    # Sesudah update
    sh('input', 'keyevent', '3'); time.sleep(2); ok(buka() and tunggu(lambda: layar() == 'home', 20, 'home'), '1.2 terbuka langsung di halaman utama, tidak mengulang persetujuan'); potret('sesudah_update')
    ok(ev("document.querySelectorAll('#homeG .k').length") == 30 and ev("document.getElementById('app').className.indexOf('bunga')>=0"), '30 kanal dan tema tetap ada'); masuk_menu()
    ok(teks('#uu') == 'Versi 1.2' and ev("document.querySelector('[data-f=limit].sel').textContent") == '2 jam', 'versi 1.2, waktu 2 jam tetap ada'); potret('menu_1.2')

    # 1.3 dikirim lewat halaman HP
    ok(ke('[data-f=phone]'), 'Lewat HP tercapai'); tekan('ok'); tunggu(lambda: layar() == 'phone', 10); time.sleep(1); alamat = teks('#url'); print('  alamat', alamat); m = re.search(r':(\d{4,5})', alamat); po = m.group(1) if m else '8090'
    adb('forward', 'tcp:8099', 'tcp:' + po)
    def kirim(jalur, b, h): return json.load(urllib.request.urlopen(urllib.request.Request('http://127.0.0.1:8099' + jalur, b, dict(h, **{'X-Layar-Anak': '1'})), timeout=90))
    try: tk = kirim('/masuk', b'token=', {'Content-Type': 'application/x-www-form-urlencoded'})['token']; r = kirim('/update', isi['1.3'], {'X-Token': tk, 'Content-Type': 'application/octet-stream'})
    except Exception as e: r = {'error': repr(e)}
    ok(r.get('ver') == '1.3', 'APK 1.3 diterima dari HP ' + json.dumps(r)); l = pasang(33); print('  langkah:', l); ok(versi() == 33, 'update 1.2 ke 1.3 terpasang lewat HP')

    # GitHub yang sebenarnya: berkas rilis proyek lain, supaya hitungan unduhan KanalKu tidak berubah
    u, sha = os.environ.get('GITHUB_URL_UJI'), os.environ.get('GITHUB_SHA_UJI')
    if u:
        sh('input', 'keyevent', '3'); time.sleep(2); buka(); tunggu(lambda: layar() == 'home', 20); tawarkan(34, '1.4', u, sha); masuk_menu(); ke('[data-f=versi]'); tekan('ok'); ok(tunggu(lambda: 'Versi 1.4 sudah ada' in teks('#vbx'), 25), 'tawaran dari GitHub'); tekan('ok')
        ok(tunggu(lambda: 'Belum berhasil' in teks('#vbx'), 120, 'unduh github'), 'berkas yang bukan APK KanalKu ditolak')
        f = '/sdcard/Android/data/%s/cache/update.apk' % P if sdk < 24 else None
        b = subprocess.run(['adb', 'exec-out', 'cat', f] if f else ['adb', 'exec-out', 'run-as', P, 'cat', 'cache/update.apk'], capture_output=True).stdout
        ok(hashlib.sha256(b).hexdigest() == sha, 'unduhan dari GitHub utuh di Android ini (%d byte)' % len(b)); potret('github')
        if gagal and 'GitHub utuh' in gagal[-1]: print(adb('logcat', '-d', '-t', '400')[-5000:])


try: main()
except Exception as e:
    import traceback; traceback.print_exc(); potret('galat'); gagal.append(repr(e))
print('permintaan:', {u: minta.count(u) for u in dict.fromkeys(minta)})
print('SEMUA LOLOS' if not gagal else 'GAGAL %d: %s' % (len(gagal), gagal)); sys.exit(bool(gagal))
