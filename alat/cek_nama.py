"""Memeriksa kanal lewat nama @ atau ID, dipisah koma di NAMA. Tidak memakai jatah pencarian; sekitar 3 unit per kanal yang ada."""
import json,os,re,urllib.error,urllib.parse,urllib.request
K=os.environ['KUNCI_API'].strip()
T={'X-Android-Package':'com.layaranak.tv','X-Android-Cert':'7745ACA5B8AEE0A5EDEAC42007D515237DEFE8E2'}
def minta(q):
    try: return json.load(urllib.request.urlopen(urllib.request.Request('https://www.googleapis.com/youtube/v3/'+q+'&key='+K,headers=T),timeout=20))
    except urllib.error.HTTPError as e: return {'items':[],'salah':e.code}
ada=set()
for n in dict.fromkeys(x.strip().lstrip('@') for x in os.environ.get('NAMA','').split(',') if x.strip()):
    r=minta('channels?part=snippet,status,statistics&'+('id='+n if re.fullmatch(r'UC[\w-]{22}',n) else 'forHandle='+urllib.parse.quote('@'+n)))
    if not r.get('items'): print('KANAL|%s|TIDAK ADA|%s'%(n,r.get('salah',''))); continue
    c=r['items'][0]; i=c['id']; s=c['snippet']; t=c['statistics']
    if i in ada: continue
    ada.add(i)
    p=minta('playlistItems?part=contentDetails&maxResults=50&playlistId=UULF'+i[2:])['items']
    v=minta('videos?part=status&maxResults=50&id='+','.join(x['contentDetails']['videoId'] for x in p))['items'] if p else []
    print('KANAL|%s|%s|%s|%s|%s|%s|%s|%d/%d|%s'%(n,i,s['title'],s.get('customUrl'),s.get('country','-'),t.get('subscriberCount','-'),t.get('videoCount'),
        sum(bool(x['status'].get('madeForKids')) for x in v),len(v),p[0]['contentDetails'].get('videoPublishedAt','')[:10] if p else '-'))
