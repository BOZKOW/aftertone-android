export const CONTENT_LIFETIME_MS=30*24*60*60*1000;
const fetchedHeader='X-Aftertone-Upstream-Fetched-At';
const expiresHeader='X-Aftertone-Content-Expires-At';
const versionHeader='X-Aftertone-Provenance-Version';

export function validProvenance(value,now=Date.now()) {
  return value?.version===1&&Number.isSafeInteger(value.fetchedAt)&&value.fetchedAt>0&&
    Number.isSafeInteger(value.expiresAt)&&value.expiresAt>value.fetchedAt&&
    value.expiresAt<=value.fetchedAt+CONTENT_LIFETIME_MS&&value.expiresAt>now;
}

export function provenanceHeaders(value) {
  return {[versionHeader]:'1',[fetchedHeader]:String(value.fetchedAt),[expiresHeader]:String(value.expiresAt)};
}

export function readProvenance(headers,now=Date.now()) {
  const fetched=headers.get(fetchedHeader),expires=headers.get(expiresHeader);
  if(headers.get(versionHeader)!=='1'||!/^\d+$/.test(fetched||'')||!/^\d+$/.test(expires||''))return null;
  const value={version:1,fetchedAt:Number(fetched),expiresAt:Number(expires)};
  return validProvenance(value,now)&&value.fetchedAt<=now+30000?value:null;
}
