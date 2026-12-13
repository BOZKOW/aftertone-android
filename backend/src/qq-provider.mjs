import {ServiceError,boundedJson,trackQuery} from './providers.mjs';
import {CoalescedLookups} from './coalesced-lookups.mjs';

/** QQ's documented Better Lyrics endpoint; no borrowed keys, private QQ desktop calls or auth bypass. */
export function createQqProvider(fetcher=fetch,clock=Date.now){
  const cache=new Map(),flights=new CoalescedLookups(4);let bytes=0,until=0;
  const ttl=3600000,limit=8*1024*1024;
  const prune=()=>{for(const[k,v]of cache)if(v.until<=clock()){bytes-=v.bytes;cache.delete(k);}};
  const cleanup=setInterval(prune,60000);cleanup.unref();
  async function get(params){
    if([...params.keys()].some(k=>!['title','artist','album','duration'].includes(k)))throw new ServiceError(400,'invalid_query','Invalid track metadata');
    const query=trackQuery(params);if(query.id)throw new ServiceError(400,'invalid_query','Track metadata required');
    const key=JSON.stringify(query);prune();
    if(clock()<until){const error=new ServiceError(429,'rate_limited','Please wait before trying again');error.retryAfter=Math.ceil((until-clock())/1000);throw error;}
    const hit=cache.get(key);if(hit)return hit.data;
    return flights.run(key,async()=>{
      const url=new URL('https://api.betterlyrics.org/qq/getLyrics');
      for(const[k,v]of Object.entries({s:query.title,a:query.artist,al:query.album,d:Math.round(query.duration)}))url.searchParams.set(k,String(v));
      const response=await fetcher(url,{headers:{Accept:'application/json','User-Agent':'Aftertone/0.71'},redirect:'error',signal:AbortSignal.timeout(30000)});
      if(response.status===429){
        const raw=response.headers.get('Retry-After'),seconds=raw&&/^\d+$/.test(raw)?Number(raw):Math.ceil((Date.parse(raw)-clock())/1000);
        const wait=Number.isFinite(seconds)?Math.max(60,Math.min(86400,seconds)):60;until=clock()+wait*1000;
        const error=new ServiceError(429,'rate_limited','Please wait before trying again');error.retryAfter=wait;throw error;
      }
      if([404,422].includes(response.status))throw new ServiceError(404,'not_found','QQ Music has no matching lyrics');
      if([401,403].includes(response.status))throw new ServiceError(503,'qq_access_unavailable','QQ Music is unavailable through this provider');
      if(!response.ok)throw new ServiceError(503,'qq_unavailable','QQ Music is temporarily unavailable');
      const data=await boundedJson(response);
      if(data.provider!=='qq'||typeof data.lyrics!=='string'||!data.lyrics.trim())throw new ServiceError(502,'qq_response_invalid','QQ Music returned an unrecognized response');
      const size=Buffer.byteLength(JSON.stringify(data));
      while(cache.size&&(cache.size>=128||bytes+size>limit)){const key=cache.keys().next().value;bytes-=cache.get(key).bytes;cache.delete(key);}
      cache.set(key,{data,bytes:size,until:clock()+ttl});bytes+=size;
      return data;
    });
  }
  get.close=()=>clearInterval(cleanup);return get;
}
