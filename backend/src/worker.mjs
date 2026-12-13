import {readProvenance,provenanceHeaders} from './provenance.mjs';
import {appConfig,androidUpdatePolicy} from './app-config.mjs';
import {CHECKER_APP,checkerEnabled,allowedInstallation,installationId,checkerInput} from './checker.mjs';
import {activationPage} from './activation.mjs';
import {authenticate,grant,hash} from './security.mjs';
import {boundedJson} from './providers.mjs';
export {Guard} from './guard.mjs';
const json=(status,body,extra={})=>Response.json(body,{status,headers:{'Cache-Control':'no-store','X-VV-Response-Layer':'worker','Strict-Transport-Security':'max-age=31536000','X-Content-Type-Options':'nosniff',...extra}});
async function guard(env,name,capacity,windowMs,nonce) {
  const r=await env.GUARDS.get(env.GUARDS.idFromName(name)).fetch('https://guard/check',{method:'POST',body:JSON.stringify({capacity,windowMs,nonce})});
  if(!r.ok)throw {status:r.status===409?409:r.status===429?429:503,code:r.status===409?'replay':r.status===429?'rate_limited':'guard_unavailable',wait:r.headers.get('Retry-After')||'10'};
}
export default {async fetch(request,env) {
  try {
    const url=new URL(request.url);
    const publicHosts=[env.PUBLIC_HOST,...(env.PUBLIC_HOST_ALIASES||'').split(',')].filter(Boolean);
    if(url.protocol!=='https:'||!publicHosts.includes(url.host))return json(400,{error:'HTTPS on the configured host is required'});
    if(url.pathname==='/health'&&request.method==='GET')return json(200,{service:'vibe-visualizer-backend',name:'Aftertone',ready:env.ENABLED==='true'});
    if(env.ENABLED!=='true')return json(503,{error:'Service not enabled'});
    const ip=request.headers.get('CF-Connecting-IP');if(!ip)return json(403,{code:'cloudflare_connection_required',error:'Cloudflare connection required'});
    await guard(env,'ip/'+await hash(ip),120,60000);
    if(url.pathname==='/v1/app-config'&&request.method==='GET') {
      const now=Date.now(),config=appConfig(env,now);
      const remaining=Math.max(0,Math.floor((Date.parse(config.expiresAt)-now)/1000));
      return json(200,config,{'Cache-Control':'public, max-age='+Math.min(60,remaining),'Date':new Date(now).toUTCString()});
    }
    if(url.pathname==='/activate'&&request.method==='GET'){const app=url.searchParams.get('app')||'android';if(app===CHECKER_APP&&!checkerEnabled(env))return json(503,{code:'checker_disabled'});return activationPage(env.TURNSTILE_SITE_KEY,app);}
    if(url.pathname==='/v1/install'&&request.method==='POST') {
      await guard(env,'register/'+await hash(ip),5,3600000);
      await guard(env,'global-register',1000,3600000);
      if(!env.TURNSTILE_SECRET||!env.INSTALL_SIGNING_SECRET)return json(503,{error:'Registration unavailable'});
      const body=await boundedJson(request,8192);
      if(typeof body.turnstileToken!=='string'||body.turnstileToken.length>2048||!body.publicKey||body.publicKey.d)return json(400,{error:'Invalid registration'});
      const app=body.app||'android';
      if(!['android',CHECKER_APP].includes(app))return json(400,{error:'Unknown application'});
      if(app===CHECKER_APP&&(!checkerEnabled(env)||!allowedInstallation(env,await installationId(body.publicKey))))return json(403,{code:'installation_not_allowed'});
      const signingSecret=app===CHECKER_APP?env.CHECKER_INSTALL_SIGNING_SECRET:env.INSTALL_SIGNING_SECRET;
      if(!signingSecret)return json(503,{code:'registration_unavailable'});
      // Atomic local replay protection supplements Turnstile's eventually consistent token reuse checks.
      await guard(env,'turnstile/'+await hash(body.turnstileToken),1,300000,'redeemed');
      const check=await fetch('https://challenges.cloudflare.com/turnstile/v0/siteverify',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({secret:env.TURNSTILE_SECRET,response:body.turnstileToken,remoteip:ip}),signal:AbortSignal.timeout(10000)});
      const verified=await boundedJson(check,16384);
      if(!verified.success||verified.hostname!==url.hostname||verified.action!=='install')return json(403,{code:'installation_verification_failed',error:'Installation verification failed'});
      if(app===CHECKER_APP&&verified.cdata!==await hash(app+'\n'+await installationId(body.publicKey)))return json(403,{code:'activation_binding_failed'});
      return json(200,{credential:await grant(signingSecret,body.publicKey,Date.now(),app),expiresIn:86400});
    }
    if(['/v1/checker/check','/v1/checker/renew'].includes(url.pathname)) {
      if(!checkerEnabled(env))return json(503,{code:'checker_disabled'});
      const checking=url.pathname==='/v1/checker/check';
      if(url.search||request.method!==(checking?'POST':'GET'))return json(400,{code:'invalid_request'});
      if(request.headers.get('X-VV-App')!==CHECKER_APP)return json(401,{code:'credential_required'});
      let body;
      if(checking){try {body=await boundedJson(request.clone(),1024);checkerInput(body);}catch{return json(400,{code:'invalid_request'});}}
      let identity;
      try {identity=await authenticate(request,env.CHECKER_INSTALL_SIGNING_SECRET,Date.now(),CHECKER_APP);}catch(e){return json(401,{code:e.code==='request_time_out_of_range'?'request_time_out_of_range':'credential_required'});}
      if(!allowedInstallation(env,await installationId(identity.key)))return json(403,{code:'installation_not_allowed'});
      await guard(env,'checker-installation/'+identity.sub,12,60000,identity.nonce);
      if(!checking)return json(200,{credential:await grant(env.CHECKER_INSTALL_SIGNING_SECRET,identity.key,Date.now(),CHECKER_APP),expiresIn:86400});
      await guard(env,'checker-ip/'+await hash(ip),30,60000);
      await guard(env,'checker-global',60,60000);
      const origin=new URL(env.ORIGIN_URL);
      if(origin.protocol!=='https:'||publicHosts.includes(origin.host)||origin.username||origin.password||!env.ORIGIN_SECRET)throw new Error('Invalid origin');
      origin.pathname='/v1/checker/check';origin.search='';
      const response=await fetch(origin,{method:'POST',headers:{'Content-Type':'application/json','X-VV-Origin-Secret':env.ORIGIN_SECRET,...(env.CF_ACCESS_CLIENT_ID&&env.CF_ACCESS_CLIENT_SECRET?{'CF-Access-Client-Id':env.CF_ACCESS_CLIENT_ID,'CF-Access-Client-Secret':env.CF_ACCESS_CLIENT_SECRET}:{})},body:JSON.stringify(body),cache:'no-store',redirect:'error',signal:AbortSignal.timeout(20000),cf:{cacheTtl:0,cacheEverything:false}});
      if(response.status===403)return json(502,{code:'origin_access_denied',error:'The backend origin rejected the request'});
      return json([200,400,429,502,503].includes(response.status)?response.status:502,await boundedJson(response,16384),{'CDN-Cache-Control':'no-store',...(response.headers.has('Retry-After')?{'Retry-After':response.headers.get('Retry-After')}:{})});
    }
    if(!['/api/lyrics','/api/spotify-lyrics','/api/canvas','/api/qq','/v1/renew'].includes(url.pathname)||request.method!=='GET')return json(404,{error:'Not found'});
    let identity;try {identity=await authenticate(request,env.INSTALL_SIGNING_SECRET);}catch{return json(401,{code:'credential_required',error:'Installation credential required'});}
    await guard(env,'installation/'+identity.sub,60,60000,identity.nonce);
    if(url.pathname==='/v1/renew')return json(200,{credential:await grant(env.INSTALL_SIGNING_SECRET,identity.key),expiresIn:86400});
    const updatePolicy=androidUpdatePolicy(env.ANDROID_UPDATE_POLICY);
    if(env.ANDROID_API_UPDATE_ENFORCEMENT==='true'&&updatePolicy.enabled) {
      const declared=request.headers.get('X-Aftertone-App-Version-Code');
      const version=Number(declared);
      const validVersion=request.headers.get('X-Aftertone-App-Id')==='android'&&
        /^\d{1,10}$/.test(declared||'')&&Number.isInteger(version)&&version<=2147483647;
      if(!validVersion||version<updatePolicy.minimumVersionCode||updatePolicy.blockedVersionCodes.includes(version)) {
        return json(426,{
          code:'app_update_required',
          reason:validVersion?'unsupported_version':'version_metadata_required',
          error:'Update Aftertone to continue using hosted lyrics.',
          expiresAt:appConfig(env).expiresAt,
          androidUpdatePolicy:updatePolicy
        });
      }
    }
    if(url.pathname==='/api/qq') {
      const allowed=new Set(['title','artist','album','duration']);
      if([...url.searchParams.keys()].some(k=>!allowed.has(k))||!url.searchParams.get('title')||!url.searchParams.get('artist'))return json(400,{code:'invalid_query'});
      if(env.QQ_PROVIDER_ENABLED!=='true')return json(503,{code:'provider_not_configured'},{'Retry-After':'60'});
      await guard(env,'qq-installation/'+identity.sub,30,60000);await guard(env,'qq-global',120,60000);
    }
    const sessionRoute=url.pathname==='/api/spotify-lyrics'||url.pathname==='/api/canvas';
    if(sessionRoute) {
      if(url.searchParams.size!==1||!/^[a-zA-Z0-9]{22}$/.test(url.searchParams.get('id')||''))return json(400,{code:'invalid_request'});
      if(env[url.pathname==='/api/canvas'?'OWN_CANVAS_ENABLED':'SPOTIFY_SESSION_ENABLED']!=='true')return json(503,{code:'provider_not_configured'},{'Retry-After':'60'});
      await guard(env,'spotify-installation/'+identity.sub,30,60000);
      await guard(env,'spotify-upstream-global',30,60000);
    }
    await guard(env,'global-upstream',1000,60000);
    const origin=new URL(env.ORIGIN_URL);
    if(origin.protocol!=='https:'||publicHosts.includes(origin.host)||origin.username||origin.password)throw new Error('Invalid origin');
    origin.pathname=url.pathname;origin.search=url.search;
    if(!env.ORIGIN_SECRET)throw new Error('Origin unavailable');
    const upstream=await fetch(origin,{headers:{'X-VV-Origin-Secret':env.ORIGIN_SECRET,...(env.CF_ACCESS_CLIENT_ID&&env.CF_ACCESS_CLIENT_SECRET?{'CF-Access-Client-Id':env.CF_ACCESS_CLIENT_ID,'CF-Access-Client-Secret':env.CF_ACCESS_CLIENT_SECRET}:{})},redirect:'manual',signal:AbortSignal.timeout(sessionRoute?60000:38000)});
    if(upstream.status>=300&&upstream.status<400)return json(502,{error:'Origin redirect refused'});
    const body=await boundedJson(upstream);
    if(sessionRoute||url.pathname==='/api/qq')return json([200,400,404,429,503].includes(upstream.status)?upstream.status:502,body,
      ...([429,503].includes(upstream.status)?[{'Retry-After':upstream.headers.get('Retry-After')||'60'}]:[]));
    const provenance=upstream.status===200?readProvenance(upstream.headers):null;
    if(upstream.status===200&&!provenance)return json(502,{code:'invalid_provenance',error:'Provider provenance unavailable'});
    return json([200,400,404,429,503].includes(upstream.status)?upstream.status:502,body,{...(provenance?provenanceHeaders(provenance):{}),...(upstream.status===429?{'Retry-After':upstream.headers.get('Retry-After')||'60'}:{})});
  }catch(e){console.error('backend_failure');if(e.status===429)return json(429,{code:'rate_limited',error:'Whoa, slow down! Please try again shortly.'},{'Retry-After':e.wait});if(e.status===409)return json(409,{code:'replay',error:'Request already used'});return json(503,{code:e.code==='guard_unavailable'?'guard_unavailable':'service_unavailable',error:'Service temporarily unavailable'});}
}};
