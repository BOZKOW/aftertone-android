import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createOrigin} from '../src/origin.mjs';
import {CONTENT_LIFETIME_MS,readProvenance,provenanceHeaders} from '../src/provenance.mjs';
import worker from '../src/worker.mjs';
import {grant,b64,hash,bytes} from '../src/security.mjs';

test('provenance rejects missing, expired, malformed, future and overlong lifetimes',()=>{
  const now=Date.now(),valid={version:1,fetchedAt:now,expiresAt:now+CONTENT_LIFETIME_MS};
  assert.deepEqual(readProvenance(new Headers(provenanceHeaders(valid)),now),valid);
  assert.equal(readProvenance(new Headers(),now),null);
  for(const value of [
    {...valid,expiresAt:now},
    {...valid,expiresAt:now+CONTENT_LIFETIME_MS+1},
    {...valid,fetchedAt:now+60000,expiresAt:now+120000}
  ])assert.equal(readProvenance(new Headers(provenanceHeaders(value)),now),null);
  const headers=new Headers(provenanceHeaders(valid));headers.set('X-Aftertone-Upstream-Fetched-At','not-a-time');
  assert.equal(readProvenance(headers,now),null);
});

test('origin preserves original fetch provenance on hits and refetches at cache expiry',async()=>{
  let now=Date.now(),calls=0;
  const secret='origin-provenance-test-secret-00000000';
  const data={Status:200,Body:{source:'spicy_lyrics',Content:[],UploadAttribution:{Uploader:{username:'unchanged',url:'https://example.com/User'}}}};
  const server=createOrigin({ORIGIN_SECRET:secret},async()=>{calls++;return data;},null,()=>now);
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  const get=()=>fetch('http://127.0.0.1:'+server.address().port+'/api/lyrics?id=0123456789012345678901',{headers:{'X-VV-Origin-Secret':secret}});
  try {
    const first=await get(),original=readProvenance(first.headers,now);
    assert.ok(original);assert.deepEqual(await first.json(),data);
    now+=1000;
    const hit=await get();assert.deepEqual(readProvenance(hit.headers,now),original);assert.equal(calls,1);await hit.arrayBuffer();
    now+=3600000;
    const fresh=await get();assert.equal(calls,2);assert.equal(readProvenance(fresh.headers,now).fetchedAt,now);await fresh.arrayBuffer();
    now+=CONTENT_LIFETIME_MS;
    const later=await get();assert.equal(calls,3);assert.equal(readProvenance(later.headers,now).fetchedAt,now);await later.arrayBuffer();
  }finally{await new Promise(resolve=>server.close(resolve));}
});

test('Worker forwards exact origin provenance on both hosts and fails closed for legacy success',async()=>{
  const now=Date.now(),value={version:1,fetchedAt:now-60000,expiresAt:now-60000+CONTENT_LIFETIME_MS};
  const keys=await crypto.subtle.generateKey({name:'ECDSA',namedCurve:'P-256'},true,['sign','verify']);
  const secret='worker-provenance-test-secret-00000000';
  const token=await grant(secret,await crypto.subtle.exportKey('jwk',keys.publicKey));
  const env={PUBLIC_HOST:'vibe.bozkow.cz',PUBLIC_HOST_ALIASES:'aftertone.bozkow.cz',ENABLED:'true',INSTALL_SIGNING_SECRET:secret,ORIGIN_URL:'https://origin.example',ORIGIN_SECRET:secret,GUARDS:{idFromName:n=>n,get:()=>({fetch:async()=>new Response('{}')})}};
  const original=globalThis.fetch;let include=true;
  globalThis.fetch=async(_,options)=>{
    return Response.json({Status:200,Body:{source:'apple_music'}},{headers:include?provenanceHeaders(value):{}});
  };
  try {
    for(const host of ['vibe.bozkow.cz','aftertone.bozkow.cz']){
      const path='/api/lyrics?id=0123456789012345678901',time=String(Math.floor(Date.now()/1000)),nonce=b64(crypto.getRandomValues(new Uint8Array(24)));
      const signature=b64(await crypto.subtle.sign({name:'ECDSA',hash:'SHA-256'},keys.privateKey,bytes(['GET',path,await hash(''),time,nonce].join('\n'))));
      const request=()=>new Request('https://'+host+path,{headers:{'CF-Connecting-IP':'127.0.0.1',Authorization:'Bearer '+token,'X-VV-Time':time,'X-VV-Nonce':nonce,'X-VV-Signature':signature}});
      include=true;const response=await worker.fetch(request(),env);assert.equal(response.status,200);assert.deepEqual(readProvenance(response.headers),value);assert.equal(response.headers.get('Cache-Control'),'no-store');
      include=false;assert.equal((await worker.fetch(request(),env)).status,502);
    }
  }finally{globalThis.fetch=original;}
});

test('origin uses upstream response date and rejects expired provenance without inventing freshness',async()=>{
  let now=Date.now(),calls=0;
  let upstreamDate=new Date(now-60000).toUTCString();
  const nativeFetch=globalThis.fetch,secret='upstream-date-test-secret-0000000000';
  globalThis.fetch=async()=>{calls++;return Response.json({Status:200,Body:{source:'apple_music'}},{headers:{Date:upstreamDate}});};
  const server=createOrigin({ORIGIN_SECRET:secret},async(params,key,fetcher)=>{
    const response=await fetcher('https://api.spicylyrics.org/v1/lyrics/0123456789012345678901',{});
    return response.json();
  },null,()=>now);
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  const get=()=>nativeFetch('http://127.0.0.1:'+server.address().port+'/api/lyrics?id=0123456789012345678901',{headers:{'X-VV-Origin-Secret':secret}});
  try {
    const first=await get(),provenance=readProvenance(first.headers,now);
    assert.equal(first.status,200);assert.equal(provenance.fetchedAt,Date.parse(upstreamDate));await first.arrayBuffer();
    now+=1000;
    const hit=await get();assert.equal(calls,1);assert.deepEqual(readProvenance(hit.headers,now),provenance);await hit.arrayBuffer();
    now=provenance.expiresAt;
    const expired=await get();assert.equal(calls,2);assert.equal(expired.status,502);
    assert.equal(expired.headers.has('X-Aftertone-Upstream-Fetched-At'),false);
    assert.equal((await expired.json()).code,'invalid_provenance');
    upstreamDate=new Date(now).toUTCString();
    const refetched=await get();assert.equal(calls,3);assert.equal(refetched.status,200);
    assert.equal(readProvenance(refetched.headers,now).fetchedAt,Date.parse(upstreamDate));await refetched.arrayBuffer();
  }finally{globalThis.fetch=nativeFetch;await new Promise(resolve=>server.close(resolve));}
});
