"""Memeriksa penanda "dibuat untuk anak" (madeForKids) pada kanal bawaan dan contoh pencarian.

Dijalankan manual lewat Actions. Butuh KUNCI_API; memakai sekitar 150 unit dan beberapa jatah pencarian."""
import json,os,re,urllib.error,urllib.parse,urllib.request
K=os.environ['KUNCI_API'].strip()
T={'X-Android-Package':'com.layaranak.tv','X-Android-Cert':'7745ACA5B8AEE0A5EDEAC42007D515237DEFE8E2'}
def minta(q):
    try: return json.load(urllib.request.urlopen(urllib.request.Request('https://www.googleapis.com/youtube/v3/'+q+'&key='+K,headers=T),timeout=20))
    except urllib.error.HTTPError as e: return {'items':[],'salah':e.code}
def bagian(uc):
    """(jumlah video terbaru yang dibuat untuk anak, jumlah diperiksa)"""
    p=minta('playlistItems?part=contentDetails&maxResults=25&playlistId=UULF'+uc[2:])
    v=[x['contentDetails']['videoId'] for x in p['items']]
    if not v: return 0,0
    s=minta('videos?part=status&id='+','.join(v))['items']
    return sum(bool(x['status'].get('madeForKids')) for x in s),len(s)
def kanal(ids): return {x['id']:x for x in minta('channels?part=snippet,status&maxResults=50&id='+','.join(ids))['items']}
src=open('app/src/main/java/com/layaranak/tv/Core.java').read(); D=[('UC'+a,b) for a,b in re.findall(r'\{"([\w-]{22})", "([^"]+)"\}',src)]
k=kanal([a for a,_ in D]); out=[]
for a,b in D:
    n,m=bagian(a); out.append('%s: kanal=%s video=%d/%d'%(b,k.get(a,{}).get('status',{}).get('madeForKids'),n,m))
for i in range(0,30,10): print('::notice title=Kanal bawaan %d::%s'%(i//10+1,'; '.join(out[i:i+10])))
for q in ('nussa','lagu anak','kartun','minecraft','dakwah'):
    r=minta('search?part=snippet&type=channel&maxResults=10&safeSearch=strict&regionCode=ID&relevanceLanguage=id&q='+urllib.parse.quote(q)); ids=[x['id']['channelId'] for x in r['items']]; k=kanal(ids) if ids else {}
    print('::notice title=Cari %s::%s'%(q,'; '.join('%s: kanal=%s video=%d/%d'%((k[a]['snippet']['title'][:28],k[a]['status'].get('madeForKids'))+bagian(a)) for a in ids if a in k)))
