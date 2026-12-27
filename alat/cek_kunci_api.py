"""Memeriksa kunci YouTube Data API dari variabel KUNCI_API. Kuncinya tidak pernah ditulis ke log.

Dipakai oleh alur rilis di GitHub Actions. Memakai sekitar 14 unit dan 1 jatah pencarian jatah harian."""
import json,os,sys,urllib.error,urllib.parse,urllib.request
K=os.environ['KUNCI_API'].strip()
def minta(q,tajuk):
    r=urllib.request.Request('https://www.googleapis.com/youtube/v3/'+q+'&key='+K,headers=tajuk)
    try: return json.load(urllib.request.urlopen(r,timeout=20))
    except urllib.error.HTTPError as e:
        try: j=json.loads(e.read().decode())['error']; return '%d %s'%(e.code,(j.get('details') or j.get('errors') or [{}])[0].get('reason'))
        except Exception: return str(e.code)
    except Exception as e: return type(e).__name__
T={'X-Android-Package':'com.layaranak.tv','X-Android-Cert':'7745ACA5B8AEE0A5EDEAC42007D515237DEFE8E2'}
a=minta('playlistItems?part=snippet&maxResults=50&playlistId=UUV2jNjJEtO0Hr3b1Es3xPJg',T)
if isinstance(a,str): print('::error title=Kunci API::Ditolak: '+a); sys.exit(1)
v=minta('videos?part=snippet,status,player&maxWidth=640&maxHeight=640&id='+','.join(x['snippet']['resourceId']['videoId'] for x in a['items']),T)
if isinstance(v,str): print('::error title=Kunci API::Detail video ditolak: '+v); sys.exit(1)
n=lambda x,k:int(x.get('player',{}).get(k) or 0)
tegak=sum(n(x,'embedHeight')>n(x,'embedWidth') for x in v['items']); ukur=sum(n(x,'embedWidth')>0 for x in v['items'])
print('::notice title=Kunci API::Diterima. %d video dibaca, %d punya ukuran, %d video tegak dibuang.'%(len(v['items']),ukur,tegak))
b=minta('channels?part=snippet&id=UCV2jNjJEtO0Hr3b1Es3xPJg',{})
if isinstance(b,str): print('::notice title=Pembatasan::Tanpa identitas KanalKu ditolak (%s).'%b)
else: print('::warning title=Pembatasan::Kunci belum dibatasi untuk aplikasi KanalKu.')
# Playlist UULF = unggahan tanpa Shorts, jauh lebih hemat jatah daripada menyaring semua unggahan.
hemat=[]
for uc in('V2jNjJEtO0Hr3b1Es3xPJg','Fjhhxye7eGjWXHfvQIAH0Q','XVCgDuD_QCkI7gTKU7-tpg','5Tg_aUYKBtpnGipTVqDDuQ'):
    p=minta('playlistItems?part=snippet&maxResults=50&playlistId=UULF'+uc,T)
    if isinstance(p,str): hemat.append('ditolak '+p); continue
    w=minta('videos?part=player,status&maxWidth=640&maxHeight=640&id='+','.join(x['snippet']['resourceId']['videoId'] for x in p['items']),T)
    hemat.append(w if isinstance(w,str) else '%d video, %d tegak, total %s'%(len(w['items']),sum(n(x,'embedHeight')>n(x,'embedWidth') for x in w['items']),p['pageInfo']['totalResults']))
print('::notice title=Daftar tanpa Shorts::'+'; '.join(hemat))
k=minta('channels?part=snippet&id=UCV2jNjJEtO0Hr3b1Es3xPJg',T)
nama='' if isinstance(k,str) or not k.get('items') else k['items'][0]['snippet'].get('customUrl','')
c=minta('channels?part=snippet&forHandle='+urllib.parse.quote(nama),T) if nama else 'tanpa nama @'
print('::notice title=Nama kanal::'+(c if isinstance(c,str) else '%s: %d kanal ditemukan.'%(nama,len(c.get('items',[])))))
s=minta('search?part=snippet&type=channel&maxResults=10&safeSearch=strict&regionCode=ID&relevanceLanguage=id&q=nussa',T)
print('::notice title=Cari kanal::'+('ditolak '+s if isinstance(s,str) else '%d kanal: %s'%(len(s.get('items',[])),', '.join(x['snippet']['title'] for x in s['items'][:4]))))
