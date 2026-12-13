import {CoalescedLookups} from './coalesced-lookups.mjs';
import {createQqProvider} from './qq-provider.mjs';
import {CONTENT_LIFETIME_MS,validProvenance,provenanceHeaders} from './provenance.mjs';
import {checkerEnabled,checkerInput,createChecker} from './checker.mjs';
import {createServer} from 'node:http';
import {timingSafeEqual} from 'node:crypto';
import {pathToFileURL} from 'node:url';
import {readFileSync} from 'node:fs';
import {spicy,ServiceError,boundedJson,trackQuery} from './providers.mjs';

export function createOrigin(env=process.env,provider=spicy,checker=null,clock=Date.now,sessionFetch=fetch) {
  const secretFile=name=>env[name+'_FILE']?readFileSync(env[name+'_FILE'],'utf8').trim():'';
  const key=env.ORIGIN_SECRET||secretFile('ORIGIN_SECRET');
  const spicyKey=env.SPICY_API_KEY||secretFile('SPICY_API_KEY');
  if(!key||key.length<32)throw new Error('ORIGIN_SECRET must be at least 32 characters');
  const checkerKey=env.CHECKER_SPICY_API_KEY||secretFile('CHECKER_SPICY_API_KEY')||(env.CHECKER_USE_SHARED_SPICY_KEY==='true'?spicyKey:'');
  // One upstream key means one budget and one Retry-After cooldown for both clients.
  let upstreamTokens=120,upstreamAt=Date.now(),upstreamUntil=0;
  async function sharedFetch(url,options) {
    const now=Date.now();upstreamTokens=Math.min(120,upstreamTokens+(now-upstreamAt)/500);upstreamAt=now;
    if(now<upstreamUntil||upstreamTokens<1){const e=new ServiceError(429,'rate_limited','Please wait before trying again');e.retryAfter=Math.max(1,Math.ceil((upstreamUntil-now)/1000));throw e;}
    upstreamTokens--;
    const response=await fetch(url,options);
    if([429,503].includes(response.status)) {
      const retry=response.headers.get('Retry-After');const n=Number(retry);
      const seconds=retry?(Number.isFinite(n)?n:Math.ceil((Date.parse(retry)-now)/1000)):60;
      upstreamUntil=Date.now()+(Number.isFinite(seconds)?Math.max(1,Math.min(86400,seconds)):60)*1000;
    }
    return response;
  }
  checker ||= createChecker(sharedFetch);
  let checkerTokens=12,checkerAt=Date.now(),checkerInflight=0;
  let tokens=120,at=Date.now(),inflight=0;
  const flights=new CoalescedLookups(16),qq=createQqProvider(sessionFetch,clock);
  // Private, bounded origin cache. Never cache failures or bypass request authentication/quotas.
  const cache=new Map();let cacheBytes=0;
  const ttl=3600000,byteLimit=16*1024*1024;
  function remember(key,data,provenance) {
    const bytes=Buffer.byteLength(JSON.stringify(data));if(bytes>byteLimit)return;
    const old=cache.get(key);if(old){cache.delete(key);cacheBytes-=old.bytes;}
    for(const [k,v]of cache)if(v.until<=clock()){cache.delete(k);cacheBytes-=v.bytes;}
    while(cache.size>=128||cacheBytes+bytes>byteLimit){const [k,v]=cache.entries().next().value;cache.delete(k);cacheBytes-=v.bytes;}
    cache.set(key,{data,bytes,provenance,cachedAt:clock(),until:clock()+ttl});cacheBytes+=bytes;
  }
  const server=createServer(async(req,res)=>{
    const reply=(status,data,retryAfter=10,extra={})=>{res.writeHead(status,{'Content-Type':'application/json','Cache-Control':'no-store','X-Content-Type-Options':'nosniff','X-VV-Response-Layer':'origin',...extra,...([429,503].includes(status)?{'Retry-After':String(retryAfter)}:{})});res.end(JSON.stringify(data));};
    const supplied=Buffer.from(req.headers['x-vv-origin-secret']||'');const expected=Buffer.from(key);
    if(supplied.length!==expected.length||!timingSafeEqual(supplied,expected))return reply(403,{code:'origin_authorization_failed',error:'Forbidden'});
    if(req.url?.split('?')[0]==='/v1/checker/check') {
      if(!checkerEnabled(env))return reply(503,{code:'checker_disabled'});
      if(req.method!=='POST'||req.url.includes('?'))return reply(400,{code:'invalid_request'});
      const now=Date.now();checkerTokens=Math.min(12,checkerTokens+(now-checkerAt)/5000);checkerAt=now;
      if(checkerTokens<1||checkerInflight>=2)return reply(429,{code:'rate_limited'});checkerTokens--;checkerInflight++;
      const controller=new AbortController();res.on('close',()=>{if(!res.writableEnded)controller.abort();});
      try {
        let size=0;const chunks=[];
        for await(const chunk of req){size+=chunk.length;if(size>1024)throw new ServiceError(400,'invalid_request','Request too large');chunks.push(chunk);}
        let body;try{body=JSON.parse(Buffer.concat(chunks).toString('utf8'));}catch{throw new ServiceError(400,'invalid_request','Invalid request');}
        const result=await checker(checkerInput(body),checkerKey,controller.signal);return reply(200,result);
      }catch(e){return reply(e instanceof ServiceError?e.status:502,{code:e instanceof ServiceError?e.code:'upstream_failure',error:'Availability check could not be completed'},e.retryAfter||60);}
      finally{checkerInflight--;}
    }
    const now=Date.now();tokens=Math.min(120,tokens+(now-at)/500);at=now;
    if(tokens<1)return reply(429,{code:'rate_limited',error:'Whoa, slow down! Please try again shortly.'});tokens--;
    if(req.method!=='GET')return reply(405,{error:'Method not allowed'});
    const url=new URL(req.url,'http://localhost');
    if(url.pathname==='/health')return reply(200,{ok:true,spicyConfigured:!!spicyKey});
    if(url.pathname==='/api/qq') {
      if(env.QQ_PROVIDER_ENABLED!=='true')return reply(503,{code:'provider_not_configured'},60);
      try{return reply(200,await qq(url.searchParams));}
      catch(error){return reply(error instanceof ServiceError?error.status:503,{code:error instanceof ServiceError?error.code:'qq_unavailable',error:error instanceof ServiceError?error.message:'QQ Music unavailable'},error.retryAfter||60);}
    }
    if(url.pathname==='/api/spotify-lyrics'||url.pathname==='/api/canvas') {
      if(url.searchParams.size!==1||!/^[A-Za-z0-9]{22}$/.test(url.searchParams.get('id')||''))return reply(400,{code:'invalid_request'});
      if(env[url.pathname==='/api/canvas'?'OWN_CANVAS_ENABLED':'SPOTIFY_SESSION_ENABLED']!=='true')return reply(503,{code:'provider_not_configured'},60);
      if(inflight>=16)return reply(429,{code:'rate_limited'},60);
      inflight++;
      const controller=new AbortController();res.on('close',()=>{if(!res.writableEnded)controller.abort();});
      try {
        const response=await sessionFetch('http://127.0.0.1:8791'+url.pathname+url.search,{headers:{'X-VV-Origin-Secret':key},redirect:'error',signal:AbortSignal.any([controller.signal,AbortSignal.timeout(58000)])});
        const body=await boundedJson(response);
        const retry=Number(response.headers.get('Retry-After'));
        return reply([200,400,404,429,503].includes(response.status)?response.status:502,body,Number.isFinite(retry)&&retry>0?Math.min(86400,retry):60);
      }catch{return reply(503,{code:'spotify_unavailable'},60);}
      finally{inflight--;}
    }
    if(url.pathname!=='/api/lyrics')return reply(404,{error:'Not found'});
    let cacheKey;
    try{cacheKey=JSON.stringify(trackQuery(url.searchParams));}catch(error){return reply(400,{code:'invalid_query',error:'Invalid track metadata'});}
    const known=cache.get(cacheKey);
    if(known&&known.until>clock()&&known.cachedAt<=clock()&&validProvenance(known.provenance,clock()))return reply(200,known.data,10,provenanceHeaders(known.provenance));
    if(known){cache.delete(cacheKey);cacheBytes-=known.bytes;}
    try {
      const result=await flights.run(cacheKey,async()=>{
        let fetchedAt,resolvedId;
        const signal=AbortSignal.timeout(35000);
        const providerFetch=async(address,options)=>{
          const startedAt=clock(),response=await sharedFetch(address,options);
          const path=new URL(address).pathname;
          if(response.ok&&path.startsWith('/v1/lyrics/')) {
            const upstreamDate=Date.parse(response.headers.get('Date'));
            fetchedAt=Number.isFinite(upstreamDate)?upstreamDate:startedAt;
            const id=path.slice('/v1/lyrics/'.length);if(/^[A-Za-z0-9]{22}$/.test(id))resolvedId=id;
          }
          return response;
        };
        const startedAt=clock();
        const data=await provider(url.searchParams,spicyKey,providerFetch,signal);
        if(signal.aborted)throw new ServiceError(503,'provider_unavailable','Lyrics provider unavailable');
        const provenance={version:1,fetchedAt:fetchedAt??startedAt,expiresAt:(fetchedAt??startedAt)+CONTENT_LIFETIME_MS};
        if(!validProvenance(provenance,clock()))throw new ServiceError(502,'invalid_provenance','Provider provenance unavailable');
        remember(cacheKey,data,provenance);
        const alias=resolvedId&&JSON.stringify({id:resolvedId});
        if(alias&&alias!==cacheKey)remember(alias,data,provenance);
        return {data,provenance};
      });
      if(!res.destroyed)reply(200,result.data,10,provenanceHeaders(result.provenance));
    } catch(error) {
      if(!res.destroyed)reply(error instanceof ServiceError?error.status:502,{code:error instanceof ServiceError?error.code:'provider_unavailable',error:error instanceof ServiceError?error.message:'Lyrics provider unavailable'},error.retryAfter||10);
    }
  });
  const cleanup=setInterval(()=>{
    for(const [key,value]of cache)if(value.until<=clock()||value.cachedAt>clock()||!validProvenance(value.provenance,clock())){cache.delete(key);cacheBytes-=value.bytes;}
  },60000);
  cleanup.unref();
  server.on('close',()=>{clearInterval(cleanup);qq.close();});
  return server;
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
  const port=Number(process.env.PORT||8788);
  if(!Number.isInteger(port)||port<1024||port>65535)throw new Error('Invalid PORT');
  createOrigin().listen(port,'127.0.0.1');
}
