import {test} from 'node:test';
import assert from 'node:assert/strict';
import {grant,authenticate,bytes,b64,hash} from '../src/security.mjs';
import {createOrigin} from '../src/origin.mjs';
import worker from '../src/worker.mjs';
import {activationPage} from '../src/activation.mjs';
const secret='test-only-android-signing-secret-123456789';
const keys=await crypto.subtle.generateKey({name:'ECDSA',namedCurve:'P-256'},true,['sign','verify']);
const jwk=await crypto.subtle.exportKey('jwk',keys.publicKey);
async function historicalCredential(app,version=2){
 const clean={...jwk};delete clean.key_ops;delete clean.ext;
 const payload=b64(bytes(JSON.stringify({v:version,...(version===2?{app}:{}),sub:await hash(JSON.stringify(clean)),key:clean,exp:Math.floor(Date.now()/1000)+3600})));
 const key=await crypto.subtle.importKey('raw',bytes(secret),{name:'HMAC',hash:'SHA-256'},false,['sign']);
 return payload+'.'+b64(await crypto.subtle.sign('HMAC',key,bytes(payload)));
}
async function request(credential){
 const path='/v1/renew',time=String(Math.floor(Date.now()/1000)),nonce=b64(crypto.getRandomValues(new Uint8Array(24)));
 const sig=b64(await crypto.subtle.sign({name:'ECDSA',hash:'SHA-256'},keys.privateKey,bytes(['GET',path,await hash(''),time,nonce].join('\n'))));
 return new Request('https://vibe.bozkow.cz'+path,{headers:{Authorization:'Bearer '+credential,'CF-Connecting-IP':'192.0.2.1','X-VV-Time':time,'X-VV-Nonce':nonce,'X-VV-Signature':sig}});
}
const env={PUBLIC_HOST:'vibe.bozkow.cz',PUBLIC_HOST_ALIASES:'aftertone.bozkow.cz',ENABLED:'true',TURNSTILE_SITE_KEY:'fixture-site',TURNSTILE_SECRET:'fixture-turnstile',INSTALL_SIGNING_SECRET:secret,GUARDS:{idFromName:n=>n,get:()=>({fetch:async()=>new Response('{}')})}};
test('legacy Android v1 and current v2 credentials retain renewal; retired app credentials cannot be reused',async()=>{
 for(const token of [await historicalCredential('android',1),await historicalCredential('android'),await grant(secret,jwk)]){
  assert.ok(await authenticate(await request(token),secret));assert.equal((await worker.fetch(await request(token),env)).status,200);
 }
 await assert.rejects(grant(secret,jwk,Date.now(),'windows-checker'));
 const retired=await historicalCredential('windows-checker');
 await assert.rejects(authenticate(await request(retired),secret));
 assert.equal((await worker.fetch(await request(retired),env)).status,401);
 await assert.rejects(authenticate(await request(retired),secret,Date.now(),'windows-checker'));
});
test('retired enrollment, activation and namespaces never reach upstream even with old enable flags',async()=>{
 const old=globalThis.fetch;let calls=0;globalThis.fetch=async()=>{calls++;throw Error('must not fetch');};
 try{
  for(const host of ['vibe.bozkow.cz','aftertone.bozkow.cz']){
   const headers={'CF-Connecting-IP':'192.0.2.1'};
   for(const path of ['/v1/checker/renew','/v1/checker/check','/v1/checker/anything']){
    const r=await worker.fetch(new Request('https://'+host+path,{headers}),{...env,CHECKER_ENABLED:'true',CHECKER_USE_SHARED_SPICY_KEY:'true'});
    assert.equal(r.status,410);assert.equal((await r.json()).code,'application_retired');assert.equal(r.headers.get('Cache-Control'),'no-store');
   }
   assert.equal((await worker.fetch(new Request('https://'+host+'/activate?app=windows-checker',{headers}),env)).status,410);
   const r=await worker.fetch(new Request('https://'+host+'/v1/install',{method:'POST',headers:{...headers,'Content-Type':'application/json'},body:JSON.stringify({app:'windows-checker',publicKey:jwk,turnstileToken:'fixture'})}),env);
   assert.equal(r.status,410);
  }
  assert.equal(calls,0);
  const page=await activationPage('fixture-site').text();assert.match(page,/vibevisualizer:\/\/backend/);assert.doesNotMatch(page,/vibechecker|Vibe Checker/);
 }finally{globalThis.fetch=old;}
});
test('origin rejects retired routes without calling provider or reading a checker key',async()=>{
 let calls=0;
 const server=createOrigin({ORIGIN_SECRET:secret,CHECKER_ENABLED:'true',CHECKER_USE_SHARED_SPICY_KEY:'true',CHECKER_SPICY_API_KEY_FILE:'/does-not-exist'},async()=>{calls++;return {};});
 await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
 try{
  const base='http://127.0.0.1:'+server.address().port;
  for(const method of ['GET','POST'])for(const path of ['/v1/checker/check','/v1/checker/renew']){
   const r=await fetch(base+path,{method,headers:{'X-VV-Origin-Secret':secret}});assert.equal(r.status,410);assert.equal((await r.json()).code,'application_retired');
  }
  assert.equal(calls,0);
 }finally{server.closeAllConnections();await new Promise(resolve=>server.close(resolve));}
});
