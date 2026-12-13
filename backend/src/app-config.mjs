// Dates are explicit instants. Invalid configuration disables the event.
function instant(value) {
  if(typeof value!=='string'||!/(Z|[+-]\d{2}:\d{2})$/.test(value))return NaN;
  return Date.parse(value);
}
// Protected Worker configuration only. Malformed rules publish a disabled policy.
export function androidUpdatePolicy(value) {
  const disabled={enabled:false,minimumVersionCode:0,blockedVersionCodes:[]};
  if(!value)return disabled;
  let policy;
  try {policy=JSON.parse(value);}catch{return disabled;}
  const validCode=code=>Number.isInteger(code)&&code>=0&&code<=2147483647;
  if(!policy||Array.isArray(policy)||typeof policy.enabled!=='boolean')return disabled;
  const minimum=policy.minimumVersionCode===undefined?0:policy.minimumVersionCode;
  const blocked=policy.blockedVersionCodes===undefined?[]:policy.blockedVersionCodes;
  if(!validCode(minimum)||!Array.isArray(blocked)||blocked.length>128||!blocked.every(validCode))return disabled;
  return {enabled:policy.enabled,minimumVersionCode:minimum,blockedVersionCodes:blocked};
}
export function appConfig(env,now=Date.now()) {
  const start=instant(env.WINTER_STARTS_AT),end=env.WINTER_ENDS_AT?instant(env.WINTER_ENDS_AT):null;
  const valid=Number.isFinite(start)&&(end===null||(Number.isFinite(end)&&end>start));
  const ended=end!==null&&Number.isFinite(end)&&now>=end;
  return {
    schemaVersion:1,
    expiresAt:new Date(end!==null&&Number.isFinite(end)&&!ended?Math.min(now+6*3600000,end):now+6*3600000).toISOString(),
    events:{winter:{
      enabled:env.WINTER_ENABLED==='true'&&valid&&!ended,
      startsAt:Number.isFinite(start)?new Date(start).toISOString():null,
      endsAt:end!==null&&Number.isFinite(end)?new Date(end).toISOString():null
    }},
    lyricsProviders:{spicy:env.ENABLED==='true',spotify:env.SPOTIFY_SESSION_ENABLED==='true',qq:env.QQ_PROVIDER_ENABLED==='true'},
    canvasProviders:{spotify:env.OWN_CANVAS_ENABLED==='true'},
    androidUpdatePolicy:androidUpdatePolicy(env.ANDROID_UPDATE_POLICY)
  };
}
