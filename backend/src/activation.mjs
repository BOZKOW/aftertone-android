export function activationPage(siteKey, app = 'android') {
  if(!/^[A-Za-z0-9_-]+$/.test(siteKey||''))return new Response('Verification unavailable',{status:503});
  if(!['android','windows-checker'].includes(app))return new Response('Unknown application',{status:400});
  const name=app === 'windows-checker' ? 'Vibe Checker' : 'Aftertone';
  const nonce=crypto.randomUUID();
  return new Response(`<!doctype html><meta name="viewport" content="width=device-width,initial-scale=1"><title>${name}</title><style nonce="${nonce}">body{background:#12121a;color:white;font:18px system-ui;max-width:480px;margin:12vh auto;padding:24px}p{line-height:1.5;color:#ccc}</style><h1>Enable community lyrics</h1><p>Verify this installation to use ${name}’s shared lyrics service. No account is needed.</p><div id="challenge"></div><p id="status" role="status" aria-live="polite"></p><p><a id="open-app" hidden rel="noreferrer">Open ${name}</a></p><script nonce="${nonce}">
window.ready=async()=>{
const params=new URLSearchParams(location.hash.slice(1));const state=params.get('state');let publicKey;
try{publicKey=JSON.parse(atob(params.get('key')));}catch{return document.getElementById('status').textContent='Open this page from ${name}.';}
if(!/^[a-f0-9]{64}$/.test(state||''))return document.getElementById('status').textContent='Activation link is invalid. Start again from ${name}.';
const canonical=JSON.stringify({crv:'P-256',kty:'EC',x:publicKey.x,y:publicKey.y});
const enc=new TextEncoder();const digest=async s=>btoa(String.fromCharCode(...new Uint8Array(await crypto.subtle.digest('SHA-256',enc.encode(s))))).replaceAll('+','-').replaceAll('/','_').replace(/=+$/,'');
const binding=await digest('${app}'+String.fromCharCode(10)+await digest(canonical));
turnstile.render('#challenge',{sitekey:'${siteKey}',action:'install',cData:binding,callback:async token=>{
const status=document.getElementById('status');status.textContent='Verifying…';const open=document.getElementById('open-app');open.hidden=true;open.removeAttribute('href');
try{const r=await fetch('/v1/install',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({app:'${app}',publicKey,turnstileToken:token})});const j=await r.json();if(!r.ok)throw Error(j.error||j.code||'Please try again.');if(typeof j.credential!=='string'||!j.credential)throw Error('Verification did not return a credential. Please try again.');
const target=new URL('${app === 'windows-checker' ? 'vibechecker://backend' : 'vibevisualizer://backend'}');target.searchParams.set('state',state);target.searchParams.set('credential',j.credential);open.href=target.href;open.hidden=false;status.textContent='Verified. Open ${name} to finish. If nothing opens automatically, use the button below.';try{location.href=target.href;}catch{status.textContent='Verified. Select Open ${name} below. If it does not open, check that the app is installed and its link handler is registered.';}
}catch(e){status.textContent=e.message;turnstile.reset();}
}});};</script><script nonce="${nonce}" src="https://challenges.cloudflare.com/turnstile/v0/api.js?onload=ready&render=explicit" async defer></script>`,{headers:{'Content-Type':'text/html; charset=utf-8','Cache-Control':'no-store','Referrer-Policy':'no-referrer','Content-Security-Policy':`default-src 'none'; script-src 'nonce-${nonce}' https://challenges.cloudflare.com; style-src 'nonce-${nonce}'; frame-src https://challenges.cloudflare.com; connect-src 'self' https://challenges.cloudflare.com; base-uri 'none'; frame-ancestors 'none'`}});
}
