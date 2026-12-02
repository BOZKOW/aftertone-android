import {activationPage} from './activation.mjs';
import {authenticate,grant,hash} from './security.mjs';
import {boundedJson} from './providers.mjs';
export {Guard} from './guard.mjs';
const json=(status,body,extra={})=>Response.json(body,{status,headers:{'Cache-Control':'no-store','Strict-Transport-Security':'max-age=31536000','X-Content-Type-Options':'nosniff',...extra}});
async function guard(env,name,capacity,windowMs,nonce) {
  const r=await env.GUARDS.get(env.GUARDS.idFromName(name)).fetch('https://guard/check',{method:'POST',body:JSON.stringify({capacity,windowMs,nonce})});
  if(!r.ok)throw {status:r.status===409?409:429,code:r.status===409?'replay':'rate_limited',wait:r.headers.get('Retry-After')||'10'};
}
export default {async fetch(request,env) {
  try {
    const url=new URL(request.url);
    if(url.protocol!=='https:'||url.host!==env.PUBLIC_HOST)return json(400,{error:'HTTPS on the configured host is required'});
    if(url.pathname==='/health'&&request.method==='GET')return json(200,{service:'vibe-visualizer-backend',ready:env.ENABLED==='true'});
    if(env.ENABLED!=='true')return json(503,{error:'Service not enabled'});
    const ip=request.headers.get('CF-Connecting-IP');if(!ip)return json(403,{error:'Cloudflare connection required'});
    await guard(env,'ip/'+await hash(ip),120,60000);
    if(url.pathname==='/activate'&&request.method==='GET')return activationPage(env.TURNSTILE_SITE_KEY);
    if(url.pathname==='/v1/install'&&request.method==='POST') {
      await guard(env,'register/'+await hash(ip),5,3600000);
      await guard(env,'global-register',1000,3600000);
      if(!env.TURNSTILE_SECRET||!env.INSTALL_SIGNING_SECRET)return json(503,{error:'Registration unavailable'});
      const body=await boundedJson(request,8192);
      if(typeof body.turnstileToken!=='string'||body.turnstileToken.length>2048||!body.publicKey||body.publicKey.d)return json(400,{error:'Invalid registration'});
      // Atomic local replay protection supplements Turnstile's eventually consistent token reuse checks.
      await guard(env,'turnstile/'+await hash(body.turnstileToken),1,300000,'redeemed');
      const check=await fetch('https://challenges.cloudflare.com/turnstile/v0/siteverify',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({secret:env.TURNSTILE_SECRET,response:body.turnstileToken,remoteip:ip}),signal:AbortSignal.timeout(10000)});
      const verified=await boundedJson(check,16384);
      if(!verified.success||verified.hostname!==env.PUBLIC_HOST||verified.action!=='install')return json(403,{error:'Installation verification failed'});
      return json(200,{credential:await grant(env.INSTALL_SIGNING_SECRET,body.publicKey),expiresIn:86400});
    }
    if(!['/api/lyrics','/v1/renew'].includes(url.pathname)||request.method!=='GET')return json(404,{error:'Not found'});
    let identity;try {identity=await authenticate(request,env.INSTALL_SIGNING_SECRET);}catch{return json(401,{code:'credential_required',error:'Installation credential required'});}
    await guard(env,'installation/'+identity.sub,60,60000,identity.nonce);
    if(url.pathname==='/v1/renew')return json(200,{credential:await grant(env.INSTALL_SIGNING_SECRET,identity.key),expiresIn:86400});
    await guard(env,'global-upstream',1000,60000);
    const origin=new URL(env.ORIGIN_URL);
    if(origin.protocol!=='https:'||origin.host===env.PUBLIC_HOST||origin.username||origin.password)throw new Error('Invalid origin');
    origin.pathname='/api/lyrics';origin.search=url.search;
    if(!env.ORIGIN_SECRET)throw new Error('Origin unavailable');
    const upstream=await fetch(origin,{headers:{'X-VV-Origin-Secret':env.ORIGIN_SECRET,...(env.CF_ACCESS_CLIENT_ID&&env.CF_ACCESS_CLIENT_SECRET?{'CF-Access-Client-Id':env.CF_ACCESS_CLIENT_ID,'CF-Access-Client-Secret':env.CF_ACCESS_CLIENT_SECRET}:{})},redirect:'manual',signal:AbortSignal.timeout(25000)});
    if(upstream.status>=300&&upstream.status<400)return json(502,{error:'Origin redirect refused'});
    const body=await boundedJson(upstream);
    return json([200,400,404,429,503].includes(upstream.status)?upstream.status:502,body,upstream.status===429?{'Retry-After':upstream.headers.get('Retry-After')||'60'}:{});
  }catch(e){console.error('backend_failure',e?.name||'Error',String(e?.message||e?.code||'unknown').slice(0,160));if(e.status===429)return json(429,{code:'rate_limited',error:'Whoa, slow down! Please try again shortly.'},{'Retry-After':e.wait});if(e.status===409)return json(409,{error:'Request already used'});return json(503,{error:'Service temporarily unavailable'});}
}};
