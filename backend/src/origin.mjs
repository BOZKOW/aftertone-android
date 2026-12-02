import {createServer} from 'node:http';
import {timingSafeEqual} from 'node:crypto';
import {pathToFileURL} from 'node:url';
import {readFileSync} from 'node:fs';
import {spicy,ServiceError} from './providers.mjs';

export function createOrigin(env=process.env,provider=spicy) {
  const secretFile=name=>env[name+'_FILE']?readFileSync(env[name+'_FILE'],'utf8').trim():'';
  const key=env.ORIGIN_SECRET||secretFile('ORIGIN_SECRET');
  const spicyKey=env.SPICY_API_KEY||secretFile('SPICY_API_KEY');
  if(!key||key.length<32)throw new Error('ORIGIN_SECRET must be at least 32 characters');
  let tokens=120,at=Date.now(),inflight=0;
  // Private, bounded origin cache. Never cache failures or bypass request authentication/quotas.
  const cache=new Map();let cacheBytes=0;
  const ttl=3600000,byteLimit=16*1024*1024;
  function remember(key,data) {
    const bytes=Buffer.byteLength(JSON.stringify(data));if(bytes>byteLimit)return;
    const old=cache.get(key);if(old){cache.delete(key);cacheBytes-=old.bytes;}
    for(const [k,v]of cache)if(v.until<=Date.now()){cache.delete(k);cacheBytes-=v.bytes;}
    while(cache.size>=128||cacheBytes+bytes>byteLimit){const [k,v]=cache.entries().next().value;cache.delete(k);cacheBytes-=v.bytes;}
    cache.set(key,{data,bytes,until:Date.now()+ttl});cacheBytes+=bytes;
  }
  return createServer(async(req,res)=>{
    const reply=(status,data,retryAfter=10)=>{res.writeHead(status,{'Content-Type':'application/json','Cache-Control':'no-store','X-Content-Type-Options':'nosniff',...(status===429?{'Retry-After':String(retryAfter)}:{})});res.end(JSON.stringify(data));};
    const supplied=Buffer.from(req.headers['x-vv-origin-secret']||'');const expected=Buffer.from(key);
    if(supplied.length!==expected.length||!timingSafeEqual(supplied,expected))return reply(403,{error:'Forbidden'});
    const now=Date.now();tokens=Math.min(120,tokens+(now-at)/500);at=now;
    if(tokens<1||inflight>=16)return reply(429,{code:'rate_limited',error:'Whoa, slow down! Please try again shortly.'});tokens--;
    if(req.method!=='GET')return reply(405,{error:'Method not allowed'});
    const url=new URL(req.url,'http://localhost');
    if(url.pathname==='/health')return reply(200,{ok:true,spicyConfigured:!!spicyKey});
    if(url.pathname!=='/api/lyrics')return reply(404,{error:'Not found'});
    const cacheKey=JSON.stringify([...url.searchParams].sort(([a],[b])=>a.localeCompare(b)));
    const known=cache.get(cacheKey);
    if(known&&known.until>Date.now())return reply(200,known.data);
    if(known){cache.delete(cacheKey);cacheBytes-=known.bytes;}
    inflight++;
    const controller=new AbortController();
    res.on('close',()=>{if(!res.writableEnded)controller.abort();});
    try {const data=await provider(url.searchParams,spicyKey,undefined,controller.signal);remember(cacheKey,data);reply(200,data);}
    catch(e){reply(e instanceof ServiceError?e.status:502,{code:e instanceof ServiceError?e.code:'provider_unavailable',error:e instanceof ServiceError?e.message:'Lyrics provider unavailable'},e.retryAfter||10);}
    finally{inflight--;}
  });
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
  const port=Number(process.env.PORT||8788);
  if(!Number.isInteger(port)||port<1024||port>65535)throw new Error('Invalid PORT');
  createOrigin().listen(port,'127.0.0.1');
}
