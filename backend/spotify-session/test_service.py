import asyncio
import os
import tempfile
import unittest
from service import Adapter,Failure,canvas_url,serve

TRACK='0123456789012345678901'
class Tests(unittest.IsolatedAsyncioTestCase):
    def setUp(self):
        self.folder=tempfile.TemporaryDirectory();self.path=os.path.join(self.folder.name,'cookie')
        with open(self.path,'w') as f:f.write('fixture-cookie-not-a-real-session')
        self.now=100.;self.adapter=Adapter(self.path,'x'*32,clock=lambda:self.now)
    def tearDown(self):self.folder.cleanup()
    async def test_missing_session_never_calls_upstream(self):
        os.unlink(self.path)
        with self.assertRaises(Failure) as c:await self.adapter.lookup('lyrics',TRACK)
        self.assertEqual('spotify_session_required',c.exception.code)
    async def test_cache_and_singleflight_avoid_duplicate_fetches_and_expire(self):
        count=0
        async def upstream(kind,id):
            nonlocal count
            count+=1;await asyncio.sleep(.01);return {'url':'https://canvaz.scdn.co/test.mp4'}
        self.adapter.upstream=upstream
        one,two=await asyncio.gather(self.adapter.lookup('canvas',TRACK),self.adapter.lookup('canvas',TRACK))
        self.assertEqual(one,two);self.assertEqual(1,count)
        self.now+=599;await self.adapter.lookup('canvas',TRACK);self.assertEqual(1,count)
        self.now+=2;await self.adapter.lookup('canvas',TRACK);self.assertEqual(2,count)
    async def test_failures_are_not_cached(self):
        count=0
        async def upstream(kind,id):
            nonlocal count
            count+=1;raise Failure(503,'spotify_unavailable')
        self.adapter.upstream=upstream
        for _ in range(2):
            with self.assertRaises(Failure):await self.adapter.lookup('lyrics',TRACK)
        self.assertEqual(2,count)
    async def test_invalid_queries_and_cooldown_never_fetch(self):
        with self.assertRaises(Failure):await self.adapter.lookup('canvas','https://example.com')
        self.adapter.until=160
        with self.assertRaises(Failure) as c:await self.adapter.lookup('canvas',TRACK)
        self.assertEqual(429,c.exception.status)
    async def test_loopback_endpoint_auth_and_query_validation(self):
        server=await asyncio.start_server(lambda r,w:serve(self.adapter,r,w),'127.0.0.1',0)
        port=server.sockets[0].getsockname()[1]
        async def get(headers=''):
            r,w=await asyncio.open_connection('127.0.0.1',port)
            w.write(('GET /health HTTP/1.1\r\nHost: localhost\r\n'+headers+'\r\n').encode());await w.drain()
            answer=await r.read();w.close();await w.wait_closed();return answer
        try:
            self.assertIn(b'403 Response',await get())
            answer=await get('X-VV-Origin-Secret: '+'x'*32+'\r\n')
            self.assertIn(b'200 Response',answer);self.assertNotIn(b'fixture-cookie',answer);self.assertNotIn(b'x'*32,answer)
        finally:server.close();await server.wait_closed()
    async def test_only_song_fields_leave_the_adapter_and_secrets_are_rejected(self):
        import hashlib
        value = self.adapter.cookie()
        self.adapter.cookie_hash = hashlib.sha256(value.encode()).digest()
        self.adapter.headers = {'authorization':'Bearer fixture-auth-token','client-token':'fixture-client-token'}
        self.adapter.minted = self.now
        class Page:
            async def evaluate(page, source, args):
                return {'status':200,'data':{'account':{'email':'private@example.invalid'},'lyrics':{'syncType':'LINE_SYNCED','provider':'Musixmatch','lines':[],'account':'discard'}}}
        self.adapter.page = Page()
        data = await self.adapter.upstream('lyrics',TRACK)
        self.assertEqual({'lyrics':{'syncType':'LINE_SYNCED','provider':'Musixmatch','lines':[]}},data)
        class UnsafePage:
            async def evaluate(page, source, args):
                return {'status':200,'data':{'lyrics':{'lines':[{'words':value}]}}}
        self.adapter.page = UnsafePage()
        with self.assertRaises(Failure):await self.adapter.upstream('lyrics',TRACK)
    def test_canvas_validation(self):
        self.assertIsNone(canvas_url({'data':{'trackUnion':{'canvas':None}}},TRACK))
        good='https://canvaz.scdn.co/item.mp4?token=fixture'
        self.assertEqual(good,canvas_url({'data':{'trackUnion':{'uri':'spotify:track:'+TRACK,'canvas':{'url':good}}}},TRACK))
        for value in ['http://canvaz.scdn.co/a.mp4','https://evil.example/a.mp4','https://canvaz.scdn.co/a.txt']:
            with self.assertRaises(Failure):canvas_url({'data':{'trackUnion':{'canvas':{'url':value}}}},TRACK)
        with self.assertRaises(Failure):canvas_url({'errors':[{'message':'fixture'}]},TRACK)
if __name__=='__main__':unittest.main()
