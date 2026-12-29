"""Uji alat/kanal.py tanpa internet."""
import copy, json, os, sys
os.chdir(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))); sys.path.insert(0, 'alat')
import kanal
A = {'@baru': 'UC' + 'b' * 22, '@dua': 'UC' + 'd' * 22, '@nussaofficialseries': 'UCV2jNjJEtO0Hr3b1Es3xPJg'}; Q = []
def minta(q):
    Q.append(q)
    if q.startswith('channels'):
        k, v = q.split('&')[-1].split('=', 1); v = kanal.urllib.parse.unquote(v); i = v if k == 'id' else A.get(v.lower())
        return [{'id': i, 'snippet': {'customUrl': '@x'}, 'statistics': {'subscriberCount': '9'}}] if i else []
    if q.startswith('playlist'): return [{'contentDetails': {'videoId': str(i)}} for i in range(5)]
    return [{'status': {'madeForKids': i > 0}} for i in range(5)]
kanal.minta = minta; kanal.BERKAS = 'uji/kanal_contoh.json'; D = json.load(open(kanal.BERKAS, encoding='utf-8'))
def ok(c, m):
    print('ok' if c else 'GAGAL', m)
    if not c: sys.exit(1)
def gagal(*a):
    o = copy.deepcopy(D)
    try: kanal.ubah(o, *a); return False
    except ValueError: return o == D
for t, h in {'https://www.youtube.com/@Baru?si=abc': 'forHandle=%40Baru', '@baru': 'forHandle=%40baru', 'baru': 'forHandle=%40baru', 'https://m.youtube.com/@baru/videos': 'forHandle=%40baru', 'https://www.youtube.com/channel/UC' + 'z' * 22 + '/videos': 'id=UC' + 'z' * 22, 'UC' + 'z' * 22: 'id=UC' + 'z' * 22, 'https://youtube.com/c/NamaLama': 'forHandle=%40NamaLama', 'https://www.youtube.com/user/lama': 'forUsername=lama'}.items(): ok(kanal.kueri(t) == h, 'tautan ' + t)
o = copy.deepcopy(D); r = kanal.ubah(o, 'Tambah atau ubah', 'https://www.youtube.com/@baru?si=ab=c', ' Kanal  "Baru" ', 'nama lain'); ok(o['kanal'][-1] == [A['@baru'], 'Kanal Baru', 'nama lain'] and o['versi'] == D['versi'] + 1 and r[0][3:] == ('Untuk anak', 'Ditambahkan'), 'menambah satu kanal'); ok(json.loads(kanal.teks(o)) == o and kanal.teks(D) == open(kanal.BERKAS, encoding='utf-8').read(), 'bentuk berkas tetap sama')
r = kanal.ubah(o, 'Tambah atau ubah', '@baru', 'Kanal Ganti'); ok(o['kanal'][-1] == [A['@baru'], 'Kanal Ganti', 'nama lain'] and len(o['kanal']) == len(D['kanal']) + 1 and r[0][4] == 'Diperbarui', 'mengubah nama tanpa dobel')
o = copy.deepcopy(D); kanal.ubah(o, 'Tambah atau ubah', '@baru=Nama Satu, @dua = Nama Dua'); ok([x[1] for x in o['kanal'][-2:]] == ['Nama Satu', 'Nama Dua'] and o['versi'] == D['versi'] + 1, 'dua sekaligus')
o = copy.deepcopy(D); kanal.ubah(o, 'Tambah atau ubah', '@baru', 'Kanal Baru', '', False); a = o['kanal'][-1][:]; kanal.ubah(o, 'Tambah atau ubah', '@baru', 'Kanal Baru'); ok(a[3:] == [1] and o['kanal'][-1][3:] == [], 'tanda belum resmi bisa dipasang dan dilepas')
o = copy.deepcopy(D); kanal.ubah(o, 'Hapus', 'bluey'); kanal.ubah(o, 'Hapus', '@nussaofficialseries'); ok(len(o['kanal']) == len(D['kanal']) - 2 and not any(x[1] in ('Bluey', 'Nussa') for x in o['kanal']), 'menghapus lewat nama atau @')
ok(kanal.label('UCV2jNjJEtO0Hr3b1Es3xPJg') == 'Untuk anak', 'kanal awal berlabel untuk anak')
ok(gagal('Tambah atau ubah', '@tidakada', 'X') and gagal('Tambah atau ubah', '@baru') and gagal('Tambah atau ubah', '') and gagal('Tambah atau ubah', 'https://youtu.be/abcdefghijk', 'X') and gagal('Tambah atau ubah', '@baru', 'x' * 41) and gagal('Hapus', '@baru') and gagal('Tambah atau ubah', '@baru, @dua', 'Satu nama'), 'isian salah ditolak, daftar tidak berubah'); ok(not any('search' in q for q in Q), 'tanpa jatah pencarian')
