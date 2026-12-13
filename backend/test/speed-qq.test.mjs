import {test} from 'node:test';
import assert from 'node:assert/strict';
import {CoalescedLookups} from '../src/coalesced-lookups.mjs';
import {createQqProvider} from '../src/qq-provider.mjs';
import {createOrigin} from '../src/origin.mjs';
const secret='fixture-secret-is-at-least-thirty-two-characters',id='0123456789012345678901';
test('coalescing shares simultaneous work, bounds unique jobs and retries failures',async()=>{
 const flights=new CoalescedLookups(1);let calls=0,finish;
 const work=()=>{calls++;return new Promise(resolve=>finish=resolve);};
 const first=flights.run('a',work),second=flights.run('a',work);await Promise.resolve();
 assert.equal(calls,1);assert.throws(()=>flights.run('b',work));finish('ok');assert.equal(await first,await second);
 await assert.rejects(flights.run('a',()=>{throw Error('fixture');}));assert.equal(await flights.run('a',()=> 'retry'),'retry');
});
test('QQ caches/coalesces exact metadata and respects rate limits without cache poisoning',async()=>{
 let calls=0,now=1000000,limited=false;
 const get=createQqProvider(async(url)=>{
  calls++;assert.equal(url.origin,'https://api.betterlyrics.org');assert.equal(url.pathname,'/qq/getLyrics');
  if(limited)return new Response('{}',{status:429,headers:{'Retry-After':'60'}});
  return Response.json({provider:'qq',lyrics:'<QrcInfos>fixture</QrcInfos>'});
 },()=>now);
 const query=new URLSearchParams({title:'Song',artist:'Artist',album:'Album',duration:'180'});
 try{
  const [a,b]=await Promise.all([get(query),get(query)]);assert.deepEqual(a,b);assert.equal(calls,1);
  now+=3599999;await get(query);assert.equal(calls,1);
  now+=2;limited=true;await assert.rejects(get(query),e=>e.status===429);assert.equal(calls,2);
  await assert.rejects(get(query),e=>e.status===429);assert.equal(calls,2);
  now+=60001;limited=false;await get(query);assert.equal(calls,3);
  await assert.rejects(get(new URLSearchParams({title:'Song',artist:'Artist',url:'https://example.com'})),e=>e.status===400);
 }finally{get.close();}
});
test('origin deduplicates cold queries and keeps provenance unchanged on aliases',async()=>{
 let calls=0,now=2000000000000;
 const provider=async(params,key,fetcher,signal)=>{
  calls++;await new Promise(r=>setTimeout(r,30));
  await fetcher('https://api.spicylyrics.org/v1/lyrics/'+id,{});return {Body:{source:'unknown'}};
 };
 const old=globalThis.fetch;
 globalThis.fetch=async(url,opts)=>String(url).startsWith('https://api.spicylyrics.org')?Response.json({}, {headers:{Date:new Date(now-1000).toUTCString()}}):old(url,opts);
 const server=createOrigin({ORIGIN_SECRET:secret},provider,null,()=>now);
 await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));const base='http://127.0.0.1:'+server.address().port;
 const get=path=>old(base+path,{headers:{'X-VV-Origin-Secret':secret}});
 try{
  const path='/api/lyrics?title=Song&artist=Artist&duration=180';
  const [a,b]=await Promise.all([get(path),get(path)]);assert.equal(calls,1);
  const fetched=a.headers.get('X-Aftertone-Upstream-Fetched-At');assert.equal(fetched,b.headers.get('X-Aftertone-Upstream-Fetched-At'));
  now+=10000;const alias=await get('/api/lyrics?id='+id);assert.equal(calls,1);assert.equal(alias.headers.get('X-Aftertone-Upstream-Fetched-At'),fetched);
 }finally{globalThis.fetch=old;server.closeAllConnections();await new Promise(resolve=>server.close(resolve));}
});
