"""Private Spotify web-session adapter for Aftertone. No login/export/admin endpoints.
Session bootstrap adapted from BOZKOW/vibe-visualizer's AGPL server helper.
"""
import asyncio
import contextlib
import hashlib
import hmac
import json
import os
import pathlib
import re
import time
from urllib.parse import urlsplit, parse_qs

ID = re.compile(r'^[A-Za-z0-9]{22}$')
HASH = re.compile(r'"canvas","query","([0-9a-f]{64})"')
FALLBACK_HASH = '575138ab27cd5c1b3e54da54d0a7cc8d85485402de26340c2145f0f6bb5e7a9f'
MAX_BODY = 2 * 1024 * 1024

class Failure(Exception):
    def __init__(self, status, code, retry=60):
        self.status, self.code, self.retry = status, code, retry

def canvas_url(payload, track_id):
    if not isinstance(payload, dict) or payload.get('errors'):
        raise Failure(502, 'spotify_response_invalid')
    track = (payload.get('data') or {}).get('trackUnion')
    if not isinstance(track, dict):
        raise Failure(502, 'spotify_response_invalid')
    if track.get('uri') not in (None, 'spotify:track:' + track_id):
        raise Failure(502, 'spotify_recording_mismatch')
    if 'canvas' not in track:
        raise Failure(502, 'spotify_response_invalid')
    canvas = track.get('canvas')
    if canvas is None:
        return None
    if not isinstance(canvas, dict):
        raise Failure(502, 'spotify_response_invalid')
    value = canvas.get('url')
    if value is None:
        return None
    u = urlsplit(value)
    if u.scheme != 'https' or u.username or u.password or not u.hostname or not (u.hostname == 'scdn.co' or u.hostname.endswith('.scdn.co')) or not u.path.lower().endswith(('.mp4', '.webm')):
        raise Failure(502, 'spotify_video_invalid')
    return value

class Adapter:
    def __init__(self, cookie_file, secret, browser_factory=None, clock=time.monotonic):
        self.cookie_file, self.secret, self.clock = pathlib.Path(cookie_file), secret, clock
        self.browser_factory = browser_factory
        self.browser = self.context = self.page = self.pw = None
        self.headers = None
        self.minted = 0
        self.cookie_hash = None
        self.query_hash = FALLBACK_HASH
        self.lock = asyncio.Lock()
        self.flights = {}
        self.cache = {}
        self.cache_bytes = 0
        self.until = 0
        self.login_until = 0
        self.budget = []

    def cookie(self):
        try:
            value = self.cookie_file.read_text(encoding='utf-8-sig').strip()
        except OSError:
            raise Failure(503, 'spotify_session_required', 300)
        if not 20 <= len(value) <= 8192 or any(ord(c) < 33 or ord(c) > 126 for c in value):
            raise Failure(503, 'spotify_session_required', 300)
        return value

    async def close(self):
        if self.browser:
            with contextlib.suppress(Exception): await self.browser.close()
        if self.pw:
            with contextlib.suppress(Exception): await self.pw.stop()

    async def mint(self, value):
        if self.clock() < self.login_until:
            raise Failure(503, 'spotify_login_required', int(self.login_until-self.clock())+1)
        if not self.browser:
            if self.browser_factory:
                self.browser = await self.browser_factory()
            else:
                from playwright.async_api import async_playwright
                self.pw = await async_playwright().start()
                self.browser = await self.pw.chromium.launch(headless=True)
        if self.context:
            await self.context.close()
        self.context = await self.browser.new_context(locale='en-US', viewport={'width':1280,'height':800})
        await self.context.add_cookies([{'name':'sp_dc','value':value,'domain':'.spotify.com','path':'/','secure':True,'httpOnly':True}])
        self.page = await self.context.new_page()
        future = asyncio.get_running_loop().create_future()
        async def requested(request):
            if future.done(): return
            u = urlsplit(request.url)
            if u.hostname not in ('api-partner.spotify.com','spclient.wg.spotify.com'):
                return
            try: headers = await request.all_headers()
            except Exception: return
            if not future.done() and headers.get('authorization','').startswith('Bearer ') and headers.get('client-token'):
                future.set_result({k:v for k,v in headers.items() if k in ('authorization','client-token','app-platform','spotify-app-version','accept-language')})
        async def response_received(response):
            u = urlsplit(response.url)
            if u.hostname == 'open.spotifycdn.com' and '/cdn/build/web-player/' in u.path and u.path.endswith('.js'):
                with contextlib.suppress(Exception):
                    body = await response.text()
                    if len(body) <= 8*1024*1024:
                        match = HASH.search(body)
                        if match: self.query_hash = match[1]
        self.page.on('request', requested)
        self.page.on('response', response_received)
        try:
            await self.page.goto('https://open.spotify.com/', wait_until='domcontentloaded', timeout=35000)
            self.headers = await asyncio.wait_for(future, 15)
        except Exception:
            self.headers = None
            self.login_until = self.clock() + 300
            raise Failure(503, 'spotify_login_required', 300)
        self.cookie_hash = hashlib.sha256(value.encode()).digest()
        self.minted = self.clock()

    async def upstream(self, kind, track_id):
        value = self.cookie()
        digest = hashlib.sha256(value.encode()).digest()
        async with self.lock:
            if not self.headers or self.clock()-self.minted >= 30*60 or self.cookie_hash != digest:
                if self.cookie_hash != digest:
                    self.login_until = 0
                    self.cookie_hash = digest
                await self.mint(value)
            if kind == 'lyrics':
                url = 'https://spclient.wg.spotify.com/color-lyrics/v2/track/'+track_id+'?format=json&vocalRemoval=false&market=from_token'
                body = None
            else:
                url = 'https://api-partner.spotify.com/pathfinder/v2/query'
                body = {'variables':{'trackUri':'spotify:track:'+track_id},'operationName':'canvas','extensions':{'persistedQuery':{'version':1,'sha256Hash':self.query_hash}}}
            result = await self.page.evaluate('''async ([url, headers, body, limit]) => {
                const response = await fetch(url, {method:body?'POST':'GET',headers:{...headers,accept:'application/json',...(body?{'content-type':'application/json'}:{})},...(body?{body:JSON.stringify(body)}:{}),signal:AbortSignal.timeout(20000),redirect:'error'});
                const retry=response.headers.get('Retry-After');
                const reader=response.body?.getReader();let size=0,chunks=[];
                if(reader)try{while(true){const {done,value}=await reader.read();if(done)break;size+=value.length;if(size>limit)throw Error('oversize');chunks.push(value);}}finally{await reader.cancel();}
                let bytes=new Uint8Array(size),offset=0;for(const c of chunks){bytes.set(c,offset);offset+=c.length;}
                let data=null;try{data=JSON.parse(new TextDecoder().decode(bytes));}catch{}
                return {status:response.status,retry,data};
            }''', [url, self.headers, body, MAX_BODY])
            status = result['status']
            if status in (401,403):
                self.headers = None
                self.login_until = self.clock()+300
                raise Failure(503, 'spotify_login_required', 300)
            if status == 429:
                try: wait = min(86400,max(60,int(result.get('retry') or 60)))
                except ValueError: wait = 60
                self.until = self.clock()+wait
                raise Failure(429,'rate_limited',wait)
            if status in (204,404):
                return {'url':None} if kind == 'canvas' else None
            if status != 200 or not isinstance(result.get('data'),dict):
                raise Failure(502,'spotify_unavailable')
            data = result['data']
            encoded = json.dumps(data)
            sensitive = [value, self.headers.get('authorization',''), self.headers.get('client-token','')]
            sensitive += [self.headers.get('authorization','').removeprefix('Bearer ')]
            if any(secret and secret in encoded for secret in sensitive):
                raise Failure(502, 'spotify_response_invalid')
            if kind == 'canvas':
                return {'url':canvas_url(data,track_id)}
            if not isinstance(data.get('lyrics'),dict) or not isinstance(data['lyrics'].get('lines'),list):
                raise Failure(502,'spotify_response_invalid')
            # Only song-lyric fields leave the adapter; never account/profile response fields.
            allowed = ('syncType','lines','provider','providerLyricsId','providerDisplayName','language','isRtlLanguage','alternatives','copyright','copyrightInfo','providerCopyright','providerExternalUrl')
            return {'lyrics':{k:v for k,v in data['lyrics'].items() if k in allowed}}

    async def lookup(self, kind, track_id):
        if kind not in ('lyrics','canvas') or not ID.fullmatch(track_id):
            raise Failure(400,'invalid_request')
        self.cookie()
        now = self.clock()
        if now < self.until: raise Failure(429,'rate_limited',int(self.until-now)+1)
        for k, item in list(self.cache.items()):
            if item[0] <= now: self.cache_bytes-=item[2];del self.cache[k]
        key = (kind,track_id)
        if key in self.cache: return self.cache[key][1]
        if key in self.flights: return await asyncio.shield(self.flights[key])
        self.budget = [t for t in self.budget if now-t<60]
        if len(self.budget)>=30 or len(self.flights)>=4: raise Failure(429,'rate_limited',60)
        self.budget.append(now)
        async def work():
            try:
                data = await asyncio.wait_for(self.upstream(kind,track_id),55)
                size = len(json.dumps(data).encode())
                while self.cache and (len(self.cache)>=128 or self.cache_bytes+size>8*1024*1024):
                    k = next(iter(self.cache));self.cache_bytes-=self.cache.pop(k)[2]
                self.cache[key] = (self.clock()+(600 if data and (kind=='lyrics' or data.get('url')) else 120),data,size)
                self.cache_bytes+=size
                return data
            finally: self.flights.pop(key,None)
        task = asyncio.create_task(work());self.flights[key]=task
        return await asyncio.shield(task)

async def serve(adapter, reader, writer):
    status, data, retry = 500, {'code':'service_unavailable'},60
    try:
        header = await asyncio.wait_for(reader.readuntil(b'\r\n\r\n'),3)
        if len(header)>8192: raise Failure(400,'invalid_request')
        lines=header.decode('ascii').split('\r\n');method,path,version=lines[0].split(' ')
        headers={}
        for line in lines[1:]:
            if not line:continue
            k,v=line.split(':',1)
            if k.lower() in headers:raise Failure(400,'invalid_request')
            headers[k.lower()]=v.strip()
        if not hmac.compare_digest(headers.get('x-vv-origin-secret',''),adapter.secret):raise Failure(403,'origin_authorization_failed')
        if method!='GET':raise Failure(405,'method_not_allowed')
        url=urlsplit(path);query=parse_qs(url.query,keep_blank_values=True)
        if url.scheme or url.netloc or headers.get('content-length','0')!='0' or 'transfer-encoding' in headers:raise Failure(400,'invalid_request')
        if url.path=='/health' and not query:
            try:adapter.cookie();configured=True
            except Failure:configured=False
            status,data=200,{'configured':configured,'ready':bool(adapter.headers)}
        else:
            kind={'/api/spotify-lyrics':'lyrics','/api/canvas':'canvas'}.get(url.path)
            if not kind or set(query)!={'id'} or len(query['id'])!=1:raise Failure(400,'invalid_request')
            data=await adapter.lookup(kind,query['id'][0]);status=404 if data is None else 200
            if data is None:data={'code':'not_found'}
    except Failure as e:status,data,retry=e.status,{'code':e.code},e.retry
    except Exception:status,data=502,{'code':'spotify_unavailable'}
    payload=json.dumps(data,separators=(',',':')).encode()
    writer.write((f'HTTP/1.1 {status} Response\r\nContent-Type: application/json\r\nCache-Control: no-store\r\nContent-Length: {len(payload)}\r\nConnection: close\r\n'+(f'Retry-After: {retry}\r\n' if status in (429,503) else '')+'\r\n').encode()+payload)
    with contextlib.suppress(Exception):await writer.drain()
    writer.close()
    with contextlib.suppress(Exception):await writer.wait_closed()

async def main():
    secret=pathlib.Path(os.environ['ORIGIN_SECRET_FILE']).read_text().strip()
    if len(secret)<32:raise SystemExit('Origin secret missing')
    adapter=Adapter(os.environ['SP_DC_FILE'],secret)
    server=await asyncio.start_server(lambda r,w:serve(adapter,r,w),'127.0.0.1',8791,limit=8192)
    try:
        async with server:await server.serve_forever()
    finally:await adapter.close()

if __name__=='__main__':asyncio.run(main())
