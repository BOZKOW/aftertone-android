import {provenanceHeaders,CONTENT_LIFETIME_MS} from '../src/provenance.mjs';
import {test} from 'node:test';
import assert from 'node:assert/strict';
import {grant,authenticate,b64,hash,bytes} from '../src/security.mjs';
import {trackQuery,exactMatch,spicy,boundedJson} from '../src/providers.mjs';
import {createOrigin} from '../src/origin.mjs';
import worker from '../src/worker.mjs';
import {Guard} from '../src/guard.mjs';
const secret='test-only-credential-signing-key-0000000000';
const time=Date.now();
const keys=await crypto.subtle.generateKey({name:'ECDSA',namedCurve:'P-256'},true,['sign','verify']);
const jwk=await crypto.subtle.exportKey('jwk',keys.publicKey);
const credential=await grant(secret,jwk,time);
async function request(path='/api/lyrics?id=0123456789012345678901') {
  const t=String(Math.floor(time/1000)),nonce=b64(crypto.getRandomValues(new Uint8Array(24)));
  const canonical=['GET',path,await hash(''),t,nonce].join('\n');
  const sig=b64(await crypto.subtle.sign({name:'ECDSA',hash:'SHA-256'},keys.privateKey,bytes(canonical)));
  return new Request('https://vibe.bozkow.cz'+path,{headers:{Authorization:'Bearer '+credential,'X-VV-Time':t,'X-VV-Nonce':nonce,'X-VV-Signature':sig}});
}
test('credentials are bound to an installation signing key and exact query',async()=>{
  const req=await request();assert.ok((await authenticate(req,secret,time)).sub);
  const changed=new Request('https://vibe.bozkow.cz/api/lyrics?id=DIFFERENT',{headers:req.headers});
  await assert.rejects(authenticate(changed,secret,time));
  await assert.rejects(authenticate(req,secret+'x',time));
  await assert.rejects(authenticate(req,secret,time+60000));
});
test('expired credentials cannot be reused with a fresh request timestamp',async()=>{
  const old=await grant(secret,jwk,time-86401000);
  const req=await request();const headers=new Headers(req.headers);headers.set('Authorization','Bearer '+old);
  await assert.rejects(authenticate(new Request(req,{headers}),secret,time));
});
test('strict track queries reject arbitrary URLs and incomplete local metadata',()=>{
  assert.throws(()=>trackQuery(new URLSearchParams({id:'https://example.com'})));
  assert.throws(()=>trackQuery(new URLSearchParams({title:'Example'})));
  assert.throws(()=>trackQuery(new URLSearchParams({title:'Example',artist:'Artist',duration:'NaN'})));
});
test('matching never selects a fuzzy or wrong-duration recording',()=>{
  const id='0123456789012345678901';
  assert.equal(exactMatch({Body:{results:[{id,tier:'exact',duration:100}]}},120),null);
  assert.equal(exactMatch({Body:{results:[{id,tier:'fuzzy',duration:120}]}},120),null);
  assert.equal(exactMatch({Body:{results:[{id,tier:'exact',duration:120}]}},120),id);
});
test('missing provider key never causes an anonymous upstream request',async()=>{
  let called=false;await assert.rejects(spicy(new URLSearchParams({id:'0123456789012345678901'}),'',()=>{called=true;}));assert.equal(called,false);
});
test('upstream attribution is returned without alteration',async()=>{
  const body={source:'spicy_lyrics',uploader:{url:'https://example.com/u'},Body:{lyrics:[]}};
  assert.deepEqual(await spicy(new URLSearchParams({id:'0123456789012345678901'}),'secret',async()=>Response.json(body)),body);
});
test('oversized provider responses are rejected',async()=>{await assert.rejects(boundedJson(new Response('x'.repeat(100)),32));});
test('worker refuses HTTP and remains disabled until configured',async()=>{
  assert.equal((await worker.fetch(new Request('http://vibe.bozkow.cz/api/lyrics'),{PUBLIC_HOST:'vibe.bozkow.cz'})).status,400);
  assert.equal((await worker.fetch(new Request('https://vibe.bozkow.cz/api/lyrics'),{PUBLIC_HOST:'vibe.bozkow.cz',ENABLED:'false'})).status,503);
});
test('guard rejects replay and enforces a quota without extending it on denial',async()=>{
  const state=new Map();const tx={get:async k=>structuredClone(state.get(k)),put:async(k,v)=>state.set(k,structuredClone(v)),setAlarm:async()=>{}};
  const storage={...tx,transaction:async f=>f(tx)};const guard=new Guard({storage});
  const call=nonce=>guard.fetch(new Request('https://internal/check',{method:'POST',body:JSON.stringify({capacity:2,windowMs:60000,nonce})}));
  assert.equal((await call('a')).status,200);assert.equal((await call('a')).status,409);
  assert.equal((await call('b')).status,200);assert.equal((await call('c')).status,429);
});
test('origin rejects direct requests and excludes the legacy web app',async()=>{
  const server=createOrigin({ORIGIN_SECRET:secret},async()=>({ok:true}));
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  try {
    const base='http://127.0.0.1:'+server.address().port;
    assert.equal((await fetch(base+'/api/lyrics')).status,403);
    assert.equal((await fetch(base+'/',{headers:{'X-VV-Origin-Secret':secret}})).status,404);
    assert.equal((await fetch(base+'/api/lyrics?id=0123456789012345678901',{headers:{'X-VV-Origin-Secret':secret}})).status,200);
  }finally{await new Promise(resolve=>server.close(resolve));}
});
test('edge forwards only origin credentials and never client authorization',async()=>{
  const original=globalThis.fetch;let forwarded;
  globalThis.fetch=async(url,options)=>{const fetchedAt=Date.now();forwarded={url:String(url),headers:options.headers};return Response.json({source:'spicy_lyrics'},{headers:provenanceHeaders({fetchedAt,expiresAt:fetchedAt+CONTENT_LIFETIME_MS})});};
  const env={PUBLIC_HOST:'vibe.bozkow.cz',ENABLED:'true',INSTALL_SIGNING_SECRET:secret,
    ORIGIN_URL:'https://origin-vibe.bozkow.cz',ORIGIN_SECRET:'origin-only-secret',CF_ACCESS_CLIENT_ID:'access-id',CF_ACCESS_CLIENT_SECRET:'access-secret',
    GUARDS:{idFromName:x=>x,get:()=>({fetch:async()=>Response.json({status:200})})}};
  try{
    const req=await request();const headers=new Headers(req.headers);headers.set('CF-Connecting-IP','192.0.2.10');
    const result=await worker.fetch(new Request(req,{headers}),env);
    assert.equal(result.status,200);assert.equal(forwarded.headers.Authorization,undefined);
    assert.equal(forwarded.headers['X-VV-Origin-Secret'],'origin-only-secret');
    assert.equal(new URL(forwarded.url).hostname,'origin-vibe.bozkow.cz');
  }finally{globalThis.fetch=original;}
});
test('unsigned requests never reach the origin',async()=>{
  const original=globalThis.fetch;let calls=0;globalThis.fetch=async()=>{calls++;return Response.json({});};
  try{
    const env={PUBLIC_HOST:'vibe.bozkow.cz',ENABLED:'true',INSTALL_SIGNING_SECRET:secret,
      GUARDS:{idFromName:x=>x,get:()=>({fetch:async()=>Response.json({status:200})})}};
    const r=await worker.fetch(new Request('https://vibe.bozkow.cz/api/lyrics?id=0123456789012345678901',{headers:{'CF-Connecting-IP':'192.0.2.10'}}),env);
    assert.equal(r.status,401);assert.equal(calls,0);
  }finally{globalThis.fetch=original;}
});
test('activation page rejects unsafe site keys and sets a restrictive browser policy',async()=>{
  const {activationPage}=await import('../src/activation.mjs');
  assert.equal(activationPage("bad'key").status,503);
  const page=activationPage('public-test-key');
  assert.match(page.headers.get('Content-Security-Policy'),/frame-ancestors 'none'/);
  assert.equal(page.headers.get('Referrer-Policy'),'no-referrer');
  assert.match(await page.text(),/No account is needed/);
});
test('origin redirects are refused instead of forwarding credentials to a second host',async()=>{
  const original=globalThis.fetch;let calls=0;
  globalThis.fetch=async()=>{calls++;return new Response(null,{status:302,headers:{Location:'https://example.com'}});};
  const env={PUBLIC_HOST:'vibe.bozkow.cz',ENABLED:'true',INSTALL_SIGNING_SECRET:secret,
    ORIGIN_URL:'https://origin-vibe.bozkow.cz',ORIGIN_SECRET:'origin-only-secret',
    GUARDS:{idFromName:x=>x,get:()=>({fetch:async()=>Response.json({status:200})})}};
  try{
    const req=await request();const headers=new Headers(req.headers);headers.set('CF-Connecting-IP','192.0.2.10');
    assert.equal((await worker.fetch(new Request(req,{headers}),env)).status,502);assert.equal(calls,1);
  }finally{globalThis.fetch=original;}
});
test('provider Retry-After blocks further upstream calls during shared cooldown',async()=>{
  let calls=0;
  const f=async()=>{calls++;return new Response(null,{status:429,headers:{'Retry-After':'120'}});};
  const params=new URLSearchParams({id:'0123456789012345678901'});
  await assert.rejects(spicy(params,'secret',f),e=>e.status===429&&e.retryAfter===120);
  await assert.rejects(spicy(params,'secret',f),e=>e.status===429&&e.retryAfter>110);
  assert.equal(calls,1);
});

test('origin reuses successful recordings but keeps authentication and recording identities separate',async()=>{
  let calls=0;const server=createOrigin({ORIGIN_SECRET:secret},async params=>({id:params.get('id'),call:++calls}));
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  try {
    const base='http://127.0.0.1:'+server.address().port;
    const headers={'X-VV-Origin-Secret':secret};
    const first=await (await fetch(base+'/api/lyrics?id=1111111111111111111111',{headers})).json();
    const repeated=await (await fetch(base+'/api/lyrics?id=1111111111111111111111',{headers})).json();
    assert.deepEqual(repeated,first);assert.equal(calls,1);
    assert.equal((await fetch(base+'/api/lyrics?id=1111111111111111111111')).status,403);
    assert.equal((await (await fetch(base+'/api/lyrics?id=2222222222222222222222',{headers})).json()).id,'2222222222222222222222');
    assert.equal(calls,2);
  }finally{await new Promise(resolve=>server.close(resolve));}
});
test('origin retries provider failures instead of caching an outage',async()=>{
  let calls=0;const server=createOrigin({ORIGIN_SECRET:secret},async()=>{if(++calls===1)throw new Error('unavailable');return {ok:true};});
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  try {
    const url='http://127.0.0.1:'+server.address().port+'/api/lyrics?id=1111111111111111111111';const headers={'X-VV-Origin-Secret':secret};
    assert.equal((await fetch(url,{headers})).status,502);
    assert.equal((await fetch(url,{headers})).status,200);assert.equal(calls,2);
  }finally{await new Promise(resolve=>server.close(resolve));}
});
test('public app config uses common guard and Spotify unavailable route authenticates',async()=>{
  const env={PUBLIC_HOST:'vibe.bozkow.cz',ENABLED:'true',INSTALL_SIGNING_SECRET:secret,WINTER_ENABLED:'true',WINTER_STARTS_AT:'2026-11-30T23:00:00Z',GUARDS:{idFromName:n=>n,get:()=>({fetch:async()=>new Response('{}')})}};
  const publicRequest=new Request('https://vibe.bozkow.cz/v1/app-config',{headers:{'CF-Connecting-IP':'127.0.0.1'}});
  const config=await worker.fetch(publicRequest,env);
  assert.equal(config.status,200);
  assert.equal(config.headers.get('Cache-Control'),'public, max-age=60');
  assert.ok(config.headers.has('Date'));
  assert.equal((await config.json()).events.winter.enabled,true);
  const path='/api/spotify-lyrics?id=0123456789012345678901';
  const unsigned=new Request('https://vibe.bozkow.cz'+path,{headers:{'CF-Connecting-IP':'127.0.0.1'}});
  assert.equal((await worker.fetch(unsigned,env)).status,401);
  const signed=await request(path);signed.headers.set('CF-Connecting-IP','127.0.0.1');
  const response=await worker.fetch(signed,env);
  assert.equal(response.status,503);
  assert.equal((await response.json()).code,'provider_not_configured');
});
test('both public hosts accept existing signatures and share replay and quota namespaces',async()=>{
  const seen=new Set(),buckets=[];
  const env={PUBLIC_HOST:'vibe.bozkow.cz',PUBLIC_HOST_ALIASES:'aftertone.bozkow.cz',ENABLED:'true',INSTALL_SIGNING_SECRET:secret,GUARDS:{idFromName:n=>n,get:n=>({fetch:async(_,options)=>{
    buckets.push(n);const {nonce}=JSON.parse(options.body);const key=n+'/'+nonce;
    if(nonce&&seen.has(key))return new Response('',{status:409});
    if(nonce)seen.add(key);return new Response('{}');
  }})}};
  const old=await request('/v1/renew');old.headers.set('CF-Connecting-IP','127.0.0.1');
  assert.equal((await worker.fetch(old.clone(),env)).status,200);
  const moved=new Request('https://aftertone.bozkow.cz/v1/renew',{headers:old.headers});
  assert.equal((await worker.fetch(moved,env)).status,409);
  const fresh=await request('/v1/renew');fresh.headers.set('CF-Connecting-IP','127.0.0.1');
  const response=await worker.fetch(new Request('https://aftertone.bozkow.cz/v1/renew',{headers:fresh.headers}),env);
  assert.equal(response.status,200);
  assert.equal(response.headers.get('Cache-Control'),'no-store');
  assert.equal(new Set(buckets.filter(n=>n.startsWith('installation/'))).size,1);
  const bad=new Request('https://aftertone.bozkow.cz/v1/renew?changed=1',{headers:fresh.headers});
  assert.equal((await worker.fetch(bad,env)).status,401);
  assert.equal((await worker.fetch(new Request('https://unapproved.example/health'),env)).status,400);
});
test('declared Android versions do not authenticate, enforce API policy or reach providers',async()=>{
  const original=globalThis.fetch;let forwards=0;
  globalThis.fetch=async(_,options)=>{
    const fetchedAt=Date.now();
    forwards++;
    for(const name of ['X-Aftertone-App-Id','X-Aftertone-App-Version','X-Aftertone-App-Version-Code'])assert.equal(options.headers[name],undefined);
    return Response.json({Status:200,Body:{source:'apple_music'}},{headers:provenanceHeaders({fetchedAt,expiresAt:fetchedAt+CONTENT_LIFETIME_MS})});
  };
  const env={PUBLIC_HOST:'vibe.bozkow.cz',PUBLIC_HOST_ALIASES:'aftertone.bozkow.cz',ENABLED:'true',INSTALL_SIGNING_SECRET:secret,ORIGIN_URL:'https://origin.example',ORIGIN_SECRET:secret,
    ANDROID_UPDATE_POLICY:JSON.stringify({enabled:true,minimumVersionCode:169001,blockedVersionCodes:[169000]}),
    GUARDS:{idFromName:n=>n,get:()=>({fetch:async()=>new Response('{}')})}};
  const declared={'CF-Connecting-IP':'127.0.0.1','X-Aftertone-App-Id':'android','X-Aftertone-App-Version':'0.69.0','X-Aftertone-App-Version-Code':'169000'};
  try{
    for(const host of ['vibe.bozkow.cz','aftertone.bozkow.cz']){
      const config=await worker.fetch(new Request('https://'+host+'/v1/app-config',{headers:declared}),env);
      assert.equal(config.status,200);assert.equal((await config.json()).androidUpdatePolicy.enabled,true);
      assert.equal((await worker.fetch(new Request('https://'+host+'/api/lyrics?id=0123456789012345678901',{headers:declared}),env)).status,401);
      const signed=await request();const headers=new Headers(signed.headers);
      for(const [name,value]of Object.entries(declared))headers.set(name,value);
      assert.equal((await worker.fetch(new Request('https://'+host+'/api/lyrics?id=0123456789012345678901',{headers}),env)).status,200);
    }
    assert.equal(forwards,2);
  }finally{globalThis.fetch=original;}
});
test('disabled Android API gate, boundaries, headerless builds and recovery remain compatible',async()=>{
  const seen=new Set(),env={PUBLIC_HOST:'vibe.bozkow.cz',PUBLIC_HOST_ALIASES:'aftertone.bozkow.cz',ENABLED:'true',INSTALL_SIGNING_SECRET:secret,
    WINTER_STARTS_AT:'2026-11-30T23:00:00Z',TURNSTILE_SITE_KEY:'test-site',CHECKER_ENABLED:'true',CHECKER_TERMS_REVIEW:'personal-metadata-only-2026-12-04',
    ANDROID_UPDATE_POLICY:JSON.stringify({enabled:true,minimumVersionCode:169000,blockedVersionCodes:[169001]}),
    ANDROID_API_UPDATE_ENFORCEMENT:'true',
    GUARDS:{idFromName:n=>n,get:n=>({fetch:async(_,options)=>{
      const {nonce}=JSON.parse(options.body),key=n+'/'+nonce;
      if(nonce&&seen.has(key))return new Response('',{status:409});
      if(nonce)seen.add(key);return new Response('{}');
    }})}};
  const path='/api/spotify-lyrics?id=0123456789012345678901';
  async function req(host,code,extra={},target=path){
    const signed=await request(target),headers=new Headers(signed.headers);
    headers.set('CF-Connecting-IP','127.0.0.1');
    if(code!==undefined){headers.set('X-Aftertone-App-Id','android');headers.set('X-Aftertone-App-Version-Code',String(code));}
    for(const [name,value]of Object.entries(extra))headers.set(name,value);
    return new Request('https://'+host+target,{headers});
  }
  for(const host of ['vibe.bozkow.cz','aftertone.bozkow.cz']){
    const legacy=await req(host);
    const blocked=await worker.fetch(legacy.clone(),env);
    assert.equal(blocked.status,426);assert.equal(blocked.headers.get('Cache-Control'),'no-store');
    const body=await blocked.json();
    assert.equal(body.code,'app_update_required');assert.equal(body.reason,'version_metadata_required');
    assert.equal(body.androidUpdatePolicy.minimumVersionCode,169000);
    assert.ok(Date.parse(body.expiresAt)>Date.now());
    assert.ok(Date.parse(body.expiresAt)<=Date.now()+6*3600000);
    assert.equal((await worker.fetch(legacy,env)).status,409);
    for(const code of [168999,169001,-1,'bad','169000.5',2147483648])assert.equal((await worker.fetch(await req(host,code),env)).status,426);
    for(const code of [169000,169002])assert.equal((await worker.fetch(await req(host,code),env)).status,503);
    assert.equal((await worker.fetch(await req(host,169000,{'X-Aftertone-App-Id':'windows-checker'}),env)).status,426);
    assert.equal((await worker.fetch(await req(host,undefined,{'X-VV-App':'windows-checker'}),env)).status,426);
    assert.equal((await worker.fetch(await req(host),{...env,ANDROID_API_UPDATE_ENFORCEMENT:'false'})).status,503);
    assert.equal((await worker.fetch(await req(host),{...env,ANDROID_UPDATE_POLICY:JSON.stringify({enabled:false,minimumVersionCode:169000})})).status,503);
    assert.equal((await worker.fetch(await req(host),{...env,ANDROID_UPDATE_POLICY:'malformed'})).status,503);
    assert.equal((await worker.fetch(await req(host,169000),{...env,ANDROID_UPDATE_POLICY:JSON.stringify({enabled:true,minimumVersionCode:169001})})).status,426);
    assert.equal((await worker.fetch(await req(host,undefined,{},'/v1/renew'),env)).status,200);
    for(const target of ['/health','/v1/app-config','/activate','/activate?app=windows-checker']){
      assert.equal((await worker.fetch(new Request('https://'+host+target,{headers:{'CF-Connecting-IP':'127.0.0.1'}}),env)).status,200);
    }
    assert.equal((await worker.fetch(new Request('https://'+host+path,{headers:{'CF-Connecting-IP':'127.0.0.1','X-Aftertone-App-Id':'android','X-Aftertone-App-Version-Code':'169000'}}),env)).status,401);
  }
});
