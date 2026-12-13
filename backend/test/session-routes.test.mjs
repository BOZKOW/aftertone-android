import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createOrigin} from '../src/origin.mjs';
import worker from '../src/worker.mjs';
import {appConfig} from '../src/app-config.mjs';
import {grant,b64,hash,bytes} from '../src/security.mjs';
const secret='fixture-secret-is-at-least-thirty-two-characters';
const id='0123456789012345678901';
test('new capabilities are opt-in and independent',()=>{
 assert.equal(appConfig({}).lyricsProviders.spotify,false);
 assert.equal(appConfig({OWN_CANVAS_ENABLED:'true'}).canvasProviders.spotify,true);
 assert.equal(appConfig({SPOTIFY_SESSION_ENABLED:'true'}).lyricsProviders.spotify,true);
});
test('origin keeps authentication, exact IDs and fixed loopback destination',async()=>{
 let seen;
 const server=createOrigin({ORIGIN_SECRET:secret,OWN_CANVAS_ENABLED:'true'},undefined,null,Date.now,async(url,options)=>{
  seen={url,headers:options.headers};return Response.json({url:'https://canvaz.scdn.co/fixture.mp4'});
 });
 await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
 const base='http://127.0.0.1:'+server.address().port;
 try {
  assert.equal((await fetch(base+'/api/canvas?id='+id)).status,403);
  assert.equal((await fetch(base+'/api/canvas?id=https://evil.example',{headers:{'X-VV-Origin-Secret':secret}})).status,400);
  assert.equal((await fetch(base+'/api/canvas?id='+id,{headers:{'X-VV-Origin-Secret':secret}})).status,200);
  assert.equal(seen.url,'http://127.0.0.1:8791/api/canvas?id='+id);
  assert.deepEqual(seen.headers,{'X-VV-Origin-Secret':secret});
 } finally {server.closeAllConnections();await new Promise(resolve=>server.close(resolve));}
});
async function request(path,version=171000) {
 const keys=await crypto.subtle.generateKey({name:'ECDSA',namedCurve:'P-256'},true,['sign','verify']);
 const jwk=await crypto.subtle.exportKey('jwk',keys.publicKey),time=Math.floor(Date.now()/1000).toString();
 const nonce=b64(crypto.getRandomValues(new Uint8Array(24)));
 const signature=b64(await crypto.subtle.sign({name:'ECDSA',hash:'SHA-256'},keys.privateKey,bytes(['GET',path,await hash(''),time,nonce].join('\n'))));
 return new Request('https://vibe.bozkow.cz'+path,{headers:{'CF-Connecting-IP':'192.0.2.1',Authorization:'Bearer '+await grant(secret,jwk),'X-VV-Time':time,'X-VV-Nonce':nonce,'X-VV-Signature':signature,'X-Aftertone-App-Id':'android','X-Aftertone-App-Version-Code':String(version)}});
}
test('worker protects Canvas with version checks and never forwards installation credentials',async()=>{
 const old=globalThis.fetch;let seen;
 const env={PUBLIC_HOST:'vibe.bozkow.cz',ENABLED:'true',INSTALL_SIGNING_SECRET:secret,OWN_CANVAS_ENABLED:'true',ORIGIN_URL:'https://origin.example',ORIGIN_SECRET:'origin-only',ANDROID_API_UPDATE_ENFORCEMENT:'true',ANDROID_UPDATE_POLICY:JSON.stringify({enabled:true,minimumVersionCode:170000,blockedVersionCodes:[]}),GUARDS:{idFromName:n=>n,get:()=>({fetch:async()=>new Response('{}')})}};
 globalThis.fetch=async(url,options)=>{seen={url:String(url),headers:options.headers};return Response.json({url:'https://canvaz.scdn.co/fixture.mp4'});};
 try {
  const blocked=await worker.fetch(await request('/api/canvas?id='+id,169999),env);
  assert.equal(blocked.status,426);assert.equal(seen,undefined);
  const ok=await worker.fetch(await request('/api/canvas?id='+id),env);
  assert.equal(ok.status,200);assert.equal(ok.headers.get('Cache-Control'),'no-store');
  assert.equal(seen.url,'https://origin.example/api/canvas?id='+id);
  assert.equal(seen.headers['X-VV-Origin-Secret'],'origin-only');assert.equal(seen.headers.Authorization,undefined);
 } finally {globalThis.fetch=old;}
});

test('QQ requires installation authorization, preserves no-cache and scopes the origin route',async()=>{
 const old=globalThis.fetch;let calls=0;
 const env={PUBLIC_HOST:'vibe.bozkow.cz',ENABLED:'true',INSTALL_SIGNING_SECRET:secret,QQ_PROVIDER_ENABLED:'true',ORIGIN_URL:'https://origin.example',ORIGIN_SECRET:'origin-only',GUARDS:{idFromName:n=>n,get:()=>({fetch:async()=>new Response('{}')})}};
 const path='/api/qq?title=Song&artist=Artist&duration=180';
 globalThis.fetch=async(url,options)=>{calls++;assert.equal(String(url),'https://origin.example'+path);assert.equal(options.headers.Authorization,undefined);return Response.json({provider:'qq',lyrics:'fixture'});};
 try {
  assert.equal((await worker.fetch(new Request('https://vibe.bozkow.cz'+path,{headers:{'CF-Connecting-IP':'192.0.2.1'}}),env)).status,401);assert.equal(calls,0);
  assert.equal((await worker.fetch(await request(path),{...env,QQ_PROVIDER_ENABLED:'false'})).status,503);assert.equal(calls,0);
  const response=await worker.fetch(await request(path),env);assert.equal(response.status,200);assert.equal(response.headers.get('Cache-Control'),'no-store');assert.equal((await response.json()).provider,'qq');assert.equal(calls,1);
 } finally {globalThis.fetch=old;}
});
