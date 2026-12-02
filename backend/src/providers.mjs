const SPICY = 'https://api.spicylyrics.org/v1/';
let spicyBackoffUntil=0;
export class ServiceError extends Error { constructor(status,code,message) {super(message);this.status=status;this.code=code;} }
export async function boundedJson(response, max = 2*1024*1024) {
  const reader=response.body?.getReader(); if (!reader) throw new ServiceError(502,'empty','Provider returned no data');
  const chunks=[]; let size=0;
  try { while(true) { const {done,value}=await reader.read();if(done)break;size+=value.length;if(size>max)throw new ServiceError(502,'oversize','Provider answer is too large');chunks.push(value); } }
  finally {await reader.cancel();}
  const all=new Uint8Array(size);let offset=0;for(const c of chunks){all.set(c,offset);offset+=c.length;}
  try{return JSON.parse(new TextDecoder().decode(all));}catch{throw new ServiceError(502,'invalid_json','Provider returned invalid data');}
}
function text(params,key,required=false) {
  const value=(params.get(key)||'').trim();
  if(value.length>240 || /[\u0000-\u001f]/.test(value) || required&&!value) throw new ServiceError(400,'invalid_query','Invalid track metadata');
  return value;
}
export function trackQuery(params) {
  const id=text(params,'id');
  if(id) {if(!/^(?:[A-Za-z0-9]{22}|[A-Z]{2}[A-Z0-9]{3}\d{7})$/.test(id))throw new ServiceError(400,'invalid_id','Invalid track ID');return {id};}
  const title=text(params,'title',true),artist=text(params,'artist',true),album=text(params,'album');
  const duration=Number(params.get('duration')||0);
  if(!Number.isFinite(duration)||duration<0||duration>86400)throw new ServiceError(400,'invalid_duration','Invalid duration');
  return {title,artist,album,duration};
}
export function exactMatch(body,duration) {
  return body?.Body?.results?.find(r => r.tier==='exact' && /^[A-Za-z0-9]{22}$/.test(r.id||'') &&
    (!duration || Number.isFinite(r.duration)&&r.duration>0&&Math.abs(r.duration-duration)<=5))?.id || null;
}
export async function spicy(params,key,fetcher=fetch,signal) {
  if(!key)throw new ServiceError(503,'no_key','Lyrics provider is not configured');
  if(spicyBackoffUntil>Date.now()){const e=new ServiceError(429,'rate_limited','Whoa, slow down! Please try again shortly.');e.retryAfter=Math.ceil((spicyBackoffUntil-Date.now())/1000);throw e;}
  const query=trackQuery(params);
  async function get(url) {
    const response=await fetcher(url,{headers:{Authorization:'Bearer '+key,Accept:'application/json'},redirect:'error',signal:signal?AbortSignal.any([signal,AbortSignal.timeout(15000)]):AbortSignal.timeout(15000)});
    if(response.status===429){
      const retry=response.headers.get('Retry-After');const seconds=Number(retry);
      const delay=retry&&Number.isFinite(seconds)?seconds:retry?Math.ceil((Date.parse(retry)-Date.now())/1000):60;
      const safe=Number.isFinite(delay)?Math.max(1,Math.min(86400,delay)):60;
      spicyBackoffUntil=Date.now()+safe*1000;
      const e=new ServiceError(429,'rate_limited','Whoa, slow down! Please try again shortly.');e.retryAfter=safe;throw e;
    }
    if(!response.ok)throw new ServiceError(response.status===404?404:502,'provider_unavailable','Lyrics provider unavailable');
    return boundedJson(response);
  }
  let id=query.id;
  if(!id) {
    const search=new URL(SPICY+'tracks/search');
    for(const [k,v]of Object.entries({...query,limit:5}))if(v)search.searchParams.set(k,String(v));
    id=exactMatch(await get(search),query.duration);
    if(!id)throw new ServiceError(404,'not_found','No matching recording found');
  }
  return get(SPICY+'lyrics/'+id);
}
