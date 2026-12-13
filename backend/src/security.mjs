const encoder = new TextEncoder();
export const bytes = s => encoder.encode(s);
export const b64 = a => btoa(String.fromCharCode(...new Uint8Array(a))).replaceAll('+','-').replaceAll('/','_').replace(/=+$/,'');
export function unb64(s) {
  if (!/^[\w-]+$/.test(s) || s.length > 12000) throw new Error('Invalid encoding');
  return Uint8Array.from(atob(s.replaceAll('-','+').replaceAll('_','/')), c => c.charCodeAt(0));
}
export const hash = async s => b64(await crypto.subtle.digest('SHA-256', typeof s === 'string' ? bytes(s) : s));
async function hmac(secret) {
  if (!secret || secret.length < 32) throw new Error('Signing key unavailable');
  return crypto.subtle.importKey('raw', bytes(secret), { name:'HMAC', hash:'SHA-256' }, false, ['sign','verify']);
}
export async function grant(secret, publicKey, now = Date.now(), app = 'android') {
  if(app !== 'android')throw new Error('Unsupported application');
  const key = await crypto.subtle.importKey('jwk', publicKey, {name:'ECDSA',namedCurve:'P-256'}, true, ['verify']);
  const clean = await crypto.subtle.exportKey('jwk', key);
  delete clean.key_ops; delete clean.ext;
  const sub = await hash(JSON.stringify(clean));
  const payload = b64(bytes(JSON.stringify({v:2, app, sub, key:clean, exp:Math.floor(now/1000)+86400})));
  return payload+'.'+b64(await crypto.subtle.sign('HMAC',await hmac(secret),bytes(payload)));
}
export async function authenticate(request, secret, now = Date.now(), app = 'android') {
  if(app !== 'android')throw new Error('Unsupported application');
  const token = request.headers.get('Authorization')?.match(/^Bearer ([\w.-]+)$/)?.[1];
  if (!token || token.length > 5000) throw new Error('Installation credential required');
  const parts = token.split('.');
  if (parts.length !== 2 || !await crypto.subtle.verify('HMAC', await hmac(secret), unb64(parts[1]), bytes(parts[0]))) throw new Error('Invalid credential');
  const payload = JSON.parse(new TextDecoder().decode(unb64(parts[0])));
  if (!([1,2].includes(payload.v)) || (payload.v === 1 ? app !== 'android' : payload.app !== app) || !Number.isFinite(payload.exp) || payload.exp <= now/1000 || typeof payload.sub !== 'string') throw new Error('Expired credential');
  const time = request.headers.get('X-VV-Time');
  const nonce = request.headers.get('X-VV-Nonce');
  if (!/^\d{10}$/.test(time || '') || Math.abs(Number(time)*1000-now) > 30000) throw Object.assign(new Error('Invalid request time'),{code:'request_time_out_of_range'});
  if (!/^[\w-]{22,64}$/.test(nonce || '')) throw new Error('Invalid request nonce');
  const signature = request.headers.get('X-VV-Signature');
  if (!signature) throw new Error('Missing signature');
  const url = new URL(request.url);
  const canonical = [request.method, url.pathname+url.search, await hash(''), time, nonce].join('\n');
  const key = await crypto.subtle.importKey('jwk',payload.key,{name:'ECDSA',namedCurve:'P-256'},false,['verify']);
  if (!await crypto.subtle.verify({name:'ECDSA',hash:'SHA-256'},key,unb64(signature),bytes(canonical))) throw new Error('Invalid signature');
  return {sub:payload.sub, nonce, key:payload.key};
}
