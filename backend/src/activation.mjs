export function activationPage(siteKey) {
  if(!/^[A-Za-z0-9_-]+$/.test(siteKey||''))return new Response('Verification unavailable',{status:503});
  const nonce=crypto.randomUUID();
  return new Response(`<!doctype html><meta name="viewport" content="width=device-width,initial-scale=1"><title>Vibe Visualizer</title><style nonce="${nonce}">body{background:#12121a;color:white;font:18px system-ui;max-width:480px;margin:12vh auto;padding:24px}p{line-height:1.5;color:#ccc}</style><h1>Enable community lyrics</h1><p>Verify this installation to use Vibe Visualizer’s shared lyrics service. No account is needed.</p><div id="challenge"></div><p id="status"></p><script nonce="${nonce}">
window.ready=()=>{
const params=new URLSearchParams(location.hash.slice(1));const state=params.get('state');let publicKey;
try{publicKey=JSON.parse(atob(params.get('key')));}catch{return document.getElementById('status').textContent='Open this page from Vibe Visualizer settings.';}
if(!/^[a-f0-9]{64}$/.test(state||''))return;
turnstile.render('#challenge',{sitekey:'${siteKey}',action:'install',callback:async token=>{
const status=document.getElementById('status');status.textContent='Verifying…';
try{const r=await fetch('/v1/install',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({publicKey,turnstileToken:token})});const j=await r.json();if(!r.ok)throw Error(j.error||'Please try again.');
const target=new URL('vibevisualizer://backend');target.searchParams.set('state',state);target.searchParams.set('credential',j.credential);location.href=target.href;status.textContent='Verified. Return to Vibe Visualizer.';
}catch(e){status.textContent=e.message;turnstile.reset();}
}});};</script><script nonce="${nonce}" src="https://challenges.cloudflare.com/turnstile/v0/api.js?onload=ready&render=explicit" async defer></script>`,{headers:{'Content-Type':'text/html; charset=utf-8','Cache-Control':'no-store','Referrer-Policy':'no-referrer','Content-Security-Policy':`default-src 'none'; script-src 'nonce-${nonce}' https://challenges.cloudflare.com; style-src 'nonce-${nonce}'; frame-src https://challenges.cloudflare.com; connect-src 'self' https://challenges.cloudflare.com; base-uri 'none'; frame-ancestors 'none'`}});
}
