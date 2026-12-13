import {test} from 'node:test';
import assert from 'node:assert/strict';
import {classify,createChecker,installationId,checkerInput} from '../src/checker.mjs';
import {grant,authenticate,bytes,b64,hash} from '../src/security.mjs';
import {createOrigin} from '../src/origin.mjs';
import worker from '../src/worker.mjs';
import {activationPage} from '../src/activation.mjs';
const id='0123456789012345678901',secret='test-only-separate-signing-secret-123456';
const key=await crypto.subtle.generateKey({name:'ECDSA',namedCurve:'P-256'},true,['sign','verify']);
const jwk=await crypto.subtle.exportKey('jwk',key.publicKey);
const fixture=(source='spicy_lyrics',Type='Syllable')=>({Status:200,Body:{id,Type,source,Content:[{secret:'RAW_LYRICS_CANARY'}],UploadAttribution:{Maker:{username:'Example',url:'https://spicylyrics.org/uid/example',secret:'PRIVATE_CANARY'}}}});
async function signed({app='windows-checker',path='/v1/checker/check',body=JSON.stringify({spotifyId:id}),credential,now=Date.now()}={}) {
  const token=credential||await grant(secret,jwk,now,app),time=String(Math.floor(now/1000)),nonce=b64(crypto.getRandomValues(new Uint8Array(24)));
  const signature=b64(await crypto.subtle.sign({name:'ECDSA',hash:'SHA-256'},key.privateKey,bytes(['POST',path,await hash(body),time,nonce].join('\n'))));
  return new Request('https://vibe.bozkow.cz'+path,{method:'POST',body,headers:{'CF-Connecting-IP':'127.0.0.1','X-VV-App':app,Authorization:'Bearer '+token,'X-VV-Time':time,'X-VV-Nonce':nonce,'X-VV-Signature':signature}});
}
test('credentials bind app and exact body, reject modified body and expired credentials',async()=>{
  const req=await signed();await authenticate(req,secret,Date.now(),'windows-checker');
  await assert.rejects(authenticate(req,secret));
  await assert.rejects(authenticate(new Request(req,{body:JSON.stringify({spotifyId:'a'.repeat(22)})}),secret,Date.now(),'windows-checker'));
  const old=await grant(secret,jwk,Date.now()-86401000,'windows-checker');await assert.rejects(authenticate(await signed({credential:old}),secret,Date.now(),'windows-checker'));
  await assert.rejects(authenticate(await signed({app:'android'}),secret,Date.now(),'windows-checker'));
});
test('classification exposes only qualifying selected word sync and sanitized attribution',()=>{
  for(const source of ['spicy_lyrics','apple_music']){const result=classify(fixture(source),id);assert.equal(result.status,'found');assert.equal(result.precision,'word');assert.equal(JSON.stringify(result).includes('CANARY'),false);}
  for(const source of ['spotify','unknown'])assert.equal(classify(fixture(source),id).status,'incomplete');
  for(const type of ['Line','Static','Unknown'])assert.equal(classify(fixture('spicy_lyrics',type),id).status,'incomplete');
  assert.equal(classify(fixture(),'a'.repeat(22)).status,'incomplete');
  assert.equal(classify({Status:200,Body:{...fixture().Body,Content:[]}},id).status,'incomplete');
  assert.equal(classify({Status:503},id).status,'incomplete');
  assert.equal(classify({Status:404,Body:{code:'track_not_found'}},id).status,'no_match');
  assert.equal(classify({Status:404,Body:{error:'lyrics_not_found'}},id).status,'no_match');
});
test('checks never cache positive or missing results; missing key never falls back',async()=>{
  let calls=0;let missing=false;
  const check=createChecker(async(url,options)=>{calls++;assert.equal(options.cache,'no-store');assert.equal(options.headers.Authorization,'Bearer checker-only');return Response.json(missing?{Status:404,Body:{code:'track_not_found'}}:fixture(),{status:missing?404:200});});
  for(let n=0;n<2;n++)assert.equal((await check(id,'checker-only')).status,'found');
  missing=true;for(let n=0;n<2;n++)assert.equal((await check(id,'checker-only')).status,'no_match');
  assert.equal(calls,4);await assert.rejects(check(id,''));assert.equal(calls,4);
});
test('provider errors are not absence; Retry-After blocks calls then permits a fresh request',async()=>{
  for(const status of [401,403,404,500]){const check=createChecker(async()=>Response.json({error:'failure'},{status}));await assert.rejects(check(id,'key'));}
  let now=100000,calls=0;
  const check=createChecker(async()=>{calls++;return calls===1?Response.json({}, {status:429,headers:{'Retry-After':'20'}}):Response.json(fixture());},()=>now);
  await assert.rejects(check(id,'key'),e=>e.status===429&&e.retryAfter===20);
  await assert.rejects(check(id,'key'));assert.equal(calls,1);now+=20001;assert.equal((await check(id,'key')).status,'found');assert.equal(calls,2);
});
test('personal allowlist, separate quotas and replay are enforced at edge',async()=>{
  const seen=new Set(),buckets=[];
  const env={PUBLIC_HOST:'vibe.bozkow.cz',ENABLED:'true',CHECKER_ENABLED:'true',CHECKER_TERMS_REVIEW:'personal-metadata-only-2026-12-04',CHECKER_INSTALL_SIGNING_SECRET:secret,CHECKER_ALLOWED_INSTALLATIONS:await installationId(jwk),ORIGIN_URL:'https://origin.example',ORIGIN_SECRET:secret,GUARDS:{idFromName:n=>n,get:n=>({fetch:async(url,options)=>{buckets.push(n);const {nonce}=JSON.parse(options.body);if(nonce){if(seen.has(nonce))return new Response('',{status:409});seen.add(nonce);}return new Response('{}');}})}};
  const req=await signed();
  // Renewal with POST is rejected before any forwarding.
  assert.equal((await worker.fetch(await signed({path:'/v1/checker/renew'}),env)).status,400);
  assert.equal((await worker.fetch(req.clone(),{...env,CHECKER_ALLOWED_INSTALLATIONS:''})).status,403);
  const original=globalThis.fetch;globalThis.fetch=async(url,options)=>{assert.equal(options.headers.Authorization,undefined);return Response.json(classify(fixture(),id));};
  try {const response=await worker.fetch(req.clone(),env);assert.equal(response.status,200);assert.equal(response.headers.get('Cache-Control'),'no-store');assert.equal((await worker.fetch(req,env)).status,409);assert.ok(buckets.some(n=>n.startsWith('checker-installation/')));assert.ok(!buckets.includes('global-upstream'));}
  finally{globalThis.fetch=original;}
  assert.equal((await worker.fetch(await signed(),{...env,CHECKER_TERMS_REVIEW:''})).status,503);
});
test('origin checker bypasses Android cache and uses only its dedicated key',async()=>{
  let calls=0;
  const server=createOrigin({ORIGIN_SECRET:secret,SPICY_API_KEY:'android-key',CHECKER_SPICY_API_KEY:'checker-key',CHECKER_ENABLED:'true',CHECKER_TERMS_REVIEW:'personal-metadata-only-2026-12-04'},()=>{throw Error('Android provider must not run');},async(track,key)=>{calls++;assert.equal(key,'checker-key');return classify(fixture(),track);});
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  try {for(let n=0;n<2;n++){const r=await fetch('http://127.0.0.1:'+server.address().port+'/v1/checker/check',{method:'POST',headers:{'X-VV-Origin-Secret':secret},body:JSON.stringify({spotifyId:id})});assert.equal(r.status,200);assert.equal(r.headers.get('Cache-Control'),'no-store');}assert.equal(calls,2);}
  finally{await new Promise(resolve=>server.close(resolve));}
});
test('activation uses fixed per-app callback and Turnstile key/app binding',async()=>{
  const page=await activationPage('valid-site-key','windows-checker').text();assert.ok(page.includes('vibechecker://backend'));assert.ok(page.includes('cData:binding'));assert.ok(!page.includes('vibevisualizer://backend'));assert.equal(activationPage('valid','arbitrary').status,400);
  assert.throws(()=>checkerInput({spotifyId:id,url:'https://elsewhere'}));assert.throws(()=>checkerInput({spotifyId:'invalid'}));
});
test('legacy Android v1 credentials remain valid only for Android',async()=>{
  const now=Date.now(),sub='legacy-installation',clean={kty:jwk.kty,crv:jwk.crv,x:jwk.x,y:jwk.y};
  const payload=b64(bytes(JSON.stringify({v:1,sub,key:clean,exp:Math.floor(now/1000)+1000})));
  const hmac=await crypto.subtle.importKey('raw',bytes(secret),{name:'HMAC',hash:'SHA-256'},false,['sign']);
  const token=payload+'.'+b64(await crypto.subtle.sign('HMAC',hmac,bytes(payload)));
  const path='/v1/renew',time=String(Math.floor(now/1000)),nonce=b64(crypto.getRandomValues(new Uint8Array(24)));
  const sig=b64(await crypto.subtle.sign({name:'ECDSA',hash:'SHA-256'},key.privateKey,bytes(['GET',path,await hash(''),time,nonce].join('\n'))));
  const req=new Request('https://vibe.bozkow.cz'+path,{headers:{Authorization:'Bearer '+token,'X-VV-Time':time,'X-VV-Nonce':nonce,'X-VV-Signature':sig}});
  assert.equal((await authenticate(req,secret,now)).sub,sub);
  await assert.rejects(authenticate(req,secret,now,'windows-checker'));
});
test('checker enrollment rejects mismatched Turnstile app/key binding',async()=>{
  const env={PUBLIC_HOST:'vibe.bozkow.cz',ENABLED:'true',TURNSTILE_SECRET:'turnstile',INSTALL_SIGNING_SECRET:secret,CHECKER_INSTALL_SIGNING_SECRET:secret,CHECKER_ENABLED:'true',CHECKER_TERMS_REVIEW:'personal-metadata-only-2026-12-04',CHECKER_ALLOWED_INSTALLATIONS:await installationId(jwk),GUARDS:{idFromName:n=>n,get:()=>({fetch:async()=>new Response('{}')})}};
  const req=()=>new Request('https://vibe.bozkow.cz/v1/install',{method:'POST',headers:{'CF-Connecting-IP':'127.0.0.1'},body:JSON.stringify({app:'windows-checker',publicKey:jwk,turnstileToken:'test-token'})});
  const original=globalThis.fetch;let binding='wrong';
  globalThis.fetch=async()=>Response.json({success:true,hostname:env.PUBLIC_HOST,action:'install',cdata:binding});
  try {assert.equal((await worker.fetch(req(),env)).status,403);binding=await hash('windows-checker\n'+await installationId(jwk));const response=await worker.fetch(req(),env);assert.equal(response.status,200);const payload=JSON.parse(new TextDecoder().decode(Uint8Array.from(atob((await response.json()).credential.split('.')[0].replaceAll('-','+').replaceAll('_','/')),c=>c.charCodeAt(0))));assert.equal(payload.app,'windows-checker');}
  finally{globalThis.fetch=original;}
});
test('executed activation page preserves identity, original state, credential and manual fallback',async()=>{
  const {runInNewContext}=await import('node:vm');
  for(const app of ['windows-checker','android']) {
    const html=await activationPage('valid-site-key',app).text();
    const script=html.match(/<script nonce="[^"]+">([\s\S]*?)<\/script>/)[1];
    const state='a'.repeat(64),nodes={status:{textContent:''},'open-app':{hidden:true,removeAttribute(name){delete this[name];}}};
    let challenge,submitted,navigation;
    const location={hash:'#'+new URLSearchParams({state,key:btoa(JSON.stringify(jwk))}),set href(value){navigation=value;throw Error('Browser blocked automatic launch');}};
    const context={window:{},location,document:{getElementById:id=>nodes[id]},URL,URLSearchParams,crypto,TextEncoder,Uint8Array,btoa,atob,Error,
      turnstile:{render:(selector,options)=>{challenge=options;},reset:()=>{}},
      fetch:async(path,options)=>{assert.equal(path,'/v1/install');submitted=JSON.parse(options.body);return Response.json({credential:'synthetic.test-only-token'});}};
    runInNewContext(script,context);await context.window.ready();await challenge.callback('synthetic-turnstile');
    assert.equal(submitted.app,app);assert.deepEqual(submitted.publicKey,jwk);
    assert.equal(challenge.cData,await hash(app+'\n'+await installationId(jwk)));
    const callback=new URL(navigation);assert.equal(callback.protocol,app==='windows-checker'?'vibechecker:':'vibevisualizer:');
    assert.equal(callback.host,'backend');assert.equal(callback.searchParams.get('state'),state);assert.equal(callback.searchParams.get('credential'),'synthetic.test-only-token');
    assert.equal(nodes['open-app'].hidden,false);assert.equal(nodes['open-app'].href,navigation);
    assert.ok(nodes.status.textContent.includes(app==='windows-checker'?'Vibe Checker':'Aftertone'));
    assert.ok(!nodes.status.textContent.includes('synthetic.test-only-token'));
  }
});
test('explicit shared-key mode shares upstream Retry-After with Android',async()=>{
  const original=globalThis.fetch;let calls=0;
  globalThis.fetch=async()=>{calls++;return Response.json({}, {status:429,headers:{'Retry-After':'60'}});};
  const server=createOrigin({ORIGIN_SECRET:secret,SPICY_API_KEY:'shared-key',CHECKER_USE_SHARED_SPICY_KEY:'true',CHECKER_ENABLED:'true',CHECKER_TERMS_REVIEW:'personal-metadata-only-2026-12-04'},async(params,key,fetcher)=>{assert.equal(key,'shared-key');return fetcher('https://api.spicylyrics.org/v1/lyrics/'+id);});
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  try {
    const base='http://127.0.0.1:'+server.address().port;
    const first=await original(base+'/v1/checker/check',{method:'POST',headers:{'X-VV-Origin-Secret':secret},body:JSON.stringify({spotifyId:id})});assert.equal(first.status,429);
    const second=await original(base+'/api/lyrics?id='+id,{headers:{'X-VV-Origin-Secret':secret}});assert.equal(second.status,429);assert.equal(calls,1);
  }finally{globalThis.fetch=original;await new Promise(resolve=>server.close(resolve));}
});
test('renewal rejection codes identify missing Cloudflare context, stale time and allowlist separately',async()=>{
  const env={PUBLIC_HOST:'vibe.bozkow.cz',ENABLED:'true',CHECKER_ENABLED:'true',CHECKER_TERMS_REVIEW:'personal-metadata-only-2026-12-04',CHECKER_INSTALL_SIGNING_SECRET:secret,CHECKER_ALLOWED_INSTALLATIONS:await installationId(jwk),GUARDS:{idFromName:n=>n,get:()=>({fetch:async()=>new Response('{}')})}};
  const missing=await worker.fetch(new Request('https://vibe.bozkow.cz/v1/checker/renew'),env);
  assert.equal(missing.status,403);assert.equal((await missing.json()).code,'cloudflare_connection_required');assert.equal(missing.headers.get('X-VV-Response-Layer'),'worker');
  const now=Date.now()-3600000,token=await grant(secret,jwk,Date.now(),'windows-checker'),time=String(Math.floor(now/1000)),nonce=b64(crypto.getRandomValues(new Uint8Array(24)));
  const signature=b64(await crypto.subtle.sign({name:'ECDSA',hash:'SHA-256'},key.privateKey,bytes(['GET','/v1/checker/renew',await hash(''),time,nonce].join('\n'))));
  const stale=new Request('https://vibe.bozkow.cz/v1/checker/renew',{headers:{'CF-Connecting-IP':'127.0.0.1','X-VV-App':'windows-checker',Authorization:'Bearer '+token,'X-VV-Time':time,'X-VV-Nonce':nonce,'X-VV-Signature':signature}});
  const response=await worker.fetch(stale,env);assert.equal(response.status,401);assert.equal((await response.json()).code,'request_time_out_of_range');
});
test('origin rejects unauthorized access with a fixed code and its own response-layer marker',async()=>{
  const server=createOrigin({ORIGIN_SECRET:secret});await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  try {const response=await fetch('http://127.0.0.1:'+server.address().port+'/v1/checker/check',{method:'POST',body:'{}'});assert.equal(response.status,403);assert.equal(response.headers.get('X-VV-Response-Layer'),'origin');assert.equal((await response.json()).code,'origin_authorization_failed');}
  finally{await new Promise(resolve=>server.close(resolve));}
});
test('dual-host enrollment binds verification to request host and retains both app identities',async()=>{
  const env={ANDROID_API_UPDATE_ENFORCEMENT:'true',ANDROID_UPDATE_POLICY:JSON.stringify({enabled:true,minimumVersionCode:2147483647}),PUBLIC_HOST:'vibe.bozkow.cz',PUBLIC_HOST_ALIASES:'aftertone.bozkow.cz',ENABLED:'true',TURNSTILE_SECRET:'test',INSTALL_SIGNING_SECRET:secret,CHECKER_INSTALL_SIGNING_SECRET:secret,CHECKER_ENABLED:'true',CHECKER_TERMS_REVIEW:'personal-metadata-only-2026-12-04',CHECKER_ALLOWED_INSTALLATIONS:await installationId(jwk),GUARDS:{idFromName:n=>n,get:()=>({fetch:async()=>new Response('{}')})}};
  const original=globalThis.fetch;
  try {
    for(const host of ['vibe.bozkow.cz','aftertone.bozkow.cz'])for(const app of ['android','windows-checker']){
      let verifiedHost=host;
      globalThis.fetch=async()=>Response.json({success:true,hostname:verifiedHost,action:'install',cdata:await hash(app+'\n'+await installationId(jwk))});
      const req=()=>new Request('https://'+host+'/v1/install',{method:'POST',headers:{'CF-Connecting-IP':'127.0.0.1'},body:JSON.stringify({app,publicKey:jwk,turnstileToken:'synthetic'})});
      const response=await worker.fetch(req(),env);assert.equal(response.status,200);
      const token=(await response.json()).credential;
      const path=app==='android'?'/v1/renew':'/v1/checker/renew';
      const time=String(Math.floor(Date.now()/1000)),nonce=b64(crypto.getRandomValues(new Uint8Array(24)));
      const signature=b64(await crypto.subtle.sign({name:'ECDSA',hash:'SHA-256'},key.privateKey,bytes(['GET',path,await hash(''),time,nonce].join('\n'))));
      const renew=new Request('https://'+host+path,{headers:{'CF-Connecting-IP':'127.0.0.1','X-VV-App':app,Authorization:'Bearer '+token,'X-VV-Time':time,'X-VV-Nonce':nonce,'X-VV-Signature':signature}});
      assert.equal((await worker.fetch(renew,env)).status,200);
      verifiedHost=host==='vibe.bozkow.cz'?'aftertone.bozkow.cz':'vibe.bozkow.cz';
      assert.equal((await worker.fetch(req(),env)).status,403);
    }
  }finally{globalThis.fetch=original;}
});
