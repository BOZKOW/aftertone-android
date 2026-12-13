import {boundedJson, ServiceError} from './providers.mjs';
import {hash} from './security.mjs';
export const CHECKER_APP='windows-checker';
export async function installationId(key) {
  if(key?.kty!=='EC'||key.crv!=='P-256'||key.d||!key.x||!key.y)throw new Error('Invalid public key');
  await crypto.subtle.importKey('jwk',key,{name:'ECDSA',namedCurve:'P-256'},false,['verify']);
  return hash(JSON.stringify({crv:'P-256',kty:'EC',x:key.x,y:key.y}));
}
export function checkerEnabled(env) {return env.CHECKER_ENABLED==='true'&&env.CHECKER_TERMS_REVIEW==='personal-metadata-only-2026-12-04';}
export function allowedInstallation(env,id) {return (env.CHECKER_ALLOWED_INSTALLATIONS||'').split(',').map(s=>s.trim()).includes(id);}
export function checkerInput(body) {
  if(!body||Object.keys(body).length!==1||!/^[A-Za-z0-9]{22}$/.test(body.spotifyId||''))throw new ServiceError(400,'invalid_id','One exact Spotify recording ID is required');
  return body.spotifyId;
}
function contributor(value) {
  if(!value||typeof value.username!=='string'||value.username.length>200)return null;
  try {const url=new URL(value.url);if(url.protocol!=='https:'||url.username||url.password)return null;return {name:value.username,url:url.href};}catch{return null;}
}
export function missingResult(data) {return data?.Status===404&&['track_not_found','lyrics_not_found'].includes(data?.Body?.error||data?.Body?.code);}
export function classify(data,id,now=Date.now()) {
  const base={spotifyId:id,checkedAt:new Date(now).toISOString(),coverage:'selected_best_only',precision:null,source:null,attribution:{uploader:null,maker:null}};
  const body=data?.Body;
  if(missingResult(data))return {...base,status:'no_match',reason:'lyrics_not_found'};
  if(data?.Status!==200||!body||body.id!==id||!Array.isArray(body.Content)||!body.Content.length)return {...base,status:'incomplete',reason:'unrecognized_response'};
  const precision={Syllable:'word',Line:'line',Static:'static'}[body.Type];
  const names={spicy_lyrics:'Spicy Lyrics community',apple_music:'Apple Music',spotify:'Spotify'};
  if(!precision||!names[body.source])return {...base,status:'incomplete',reason:'unrecognized_source_or_precision'};
  base.precision=precision;base.source={id:body.source,name:names[body.source]};
  base.attribution={uploader:contributor(body.UploadAttribution?.Uploader),maker:contributor(body.UploadAttribution?.Maker)};
  if(precision==='word'&&['spicy_lyrics','apple_music'].includes(body.source))return {...base,status:'found'};
  // The endpoint cannot independently inspect both providers. Never infer absence from a masked result.
  return {...base,status:'incomplete',reason:'qualifying_sources_not_independently_available'};
}
export function createChecker(fetcher=fetch,clock=Date.now) {
  let blockedUntil=0;
  return async(id,key,signal)=>{
    if(!key)throw new ServiceError(503,'checker_not_configured','Checker provider is not configured');
    if(clock()<blockedUntil){const e=new ServiceError(429,'rate_limited','Please wait before checking again');e.retryAfter=Math.ceil((blockedUntil-clock())/1000);throw e;}
    let response;
    try {response=await fetcher('https://api.spicylyrics.org/v1/lyrics/'+id,{headers:{Authorization:'Bearer '+key,Accept:'application/json','Cache-Control':'no-cache'},cache:'no-store',redirect:'error',signal:signal?AbortSignal.any([signal,AbortSignal.timeout(15000)]):AbortSignal.timeout(15000)});}catch(e){if(e instanceof ServiceError)throw e;throw new ServiceError(502,'upstream_unavailable','Availability check failed');}
    if(response.status===429||response.status===503){
      const retry=response.headers.get('Retry-After');const number=Number(retry);
      const seconds=retry?(Number.isFinite(number)?number:Math.ceil((Date.parse(retry)-clock())/1000)):60;
      const wait=Number.isFinite(seconds)?Math.max(1,Math.min(86400,seconds)):60;
      blockedUntil=clock()+wait*1000;const e=new ServiceError(response.status,'upstream_busy','Provider is temporarily unavailable');e.retryAfter=wait;throw e;
    }
    if(!response.ok&&response.status!==404)throw new ServiceError(502,'upstream_failure','Availability check failed');
    const data=await boundedJson(response);
    if(response.status===404&&!(missingResult(data)))throw new ServiceError(502,'unrecognized_response','Provider returned an unrecognized response');
    const result=classify(data,id,clock());
    return result;
  };
}
