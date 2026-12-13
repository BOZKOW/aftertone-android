import {test} from 'node:test';
import assert from 'node:assert/strict';
import {appConfig} from '../src/app-config.mjs';
test('seasonal lease is bounded by six hours and an exclusive event end',()=>{
  const now=Date.parse('2026-12-06T12:00:00Z');
  const env={ENABLED:'true',WINTER_ENABLED:'true',WINTER_STARTS_AT:'2026-11-30T23:00:00Z'};
  const config=appConfig(env,now);
  assert.equal(config.events.winter.enabled,true);
  assert.equal(config.lyricsProviders.spotify,false);
  assert.equal(Date.parse(config.expiresAt),now+6*3600000);
  assert.equal(appConfig({...env,WINTER_ENDS_AT:'2026-12-06T13:00:00Z'},now).expiresAt,'2026-12-06T13:00:00.000Z');
  assert.equal(appConfig({...env,WINTER_STARTS_AT:'2026-12-01'},now).events.winter.enabled,false);
  assert.equal(appConfig({...env,WINTER_ENABLED:'false'},now).events.winter.enabled,false);
});
test('update policy defaults disabled and does not change existing config fields',()=>{
  const now=Date.parse('2026-12-08T12:00:00Z');
  const env={ENABLED:'true',WINTER_ENABLED:'true',WINTER_STARTS_AT:'2026-11-30T23:00:00Z',WINTER_ENDS_AT:'2026-12-31T23:00:00Z'};
  const baseline=appConfig(env,now);
  assert.deepEqual(baseline.androidUpdatePolicy,{enabled:false,minimumVersionCode:0,blockedVersionCodes:[]});
  const configured=appConfig({...env,ANDROID_UPDATE_POLICY:JSON.stringify({enabled:true,minimumVersionCode:169000,blockedVersionCodes:[169001]})},now);
  const {androidUpdatePolicy,...existing}=configured;
  const {androidUpdatePolicy:ignored,...before}=baseline;
  assert.deepEqual(existing,before);
  assert.deepEqual(androidUpdatePolicy,{enabled:true,minimumVersionCode:169000,blockedVersionCodes:[169001]});
});

test('policy fixtures preserve Android minimum, exact block, disable and lease boundaries',()=>{
  const now=Date.parse('2026-12-08T12:00:00Z');
  const env={WINTER_STARTS_AT:'2026-11-30T23:00:00Z'};
  const configured=enabled=>appConfig({...env,ANDROID_UPDATE_POLICY:JSON.stringify({enabled,minimumVersionCode:169000,blockedVersionCodes:[169001]})},now);
  // Client contract oracle only; the backend performs no API-level version enforcement.
  const blocks=(config,version,at)=>config.androidUpdatePolicy.enabled&&at<Date.parse(config.expiresAt)&&
    (version<config.androidUpdatePolicy.minimumVersionCode||config.androidUpdatePolicy.blockedVersionCodes.includes(version));
  const enabled=configured(true),disabled=configured(false);
  assert.equal(blocks(enabled,168999,now),true);
  assert.equal(blocks(enabled,169000,now),false);
  assert.equal(blocks(enabled,169001,now),true);
  assert.equal(blocks(enabled,169002,now),false);
  assert.equal(blocks(disabled,168999,now),false);
  assert.equal(blocks(disabled,169001,now),false);
  const expiry=Date.parse(enabled.expiresAt);
  assert.equal(expiry-now,6*3600000);
  assert.equal(blocks(enabled,169001,expiry-1),true);
  assert.equal(blocks(enabled,169001,expiry),false);
  assert.equal(blocks(enabled,169001,expiry+1),false);
});

test('malformed protected policy configuration is nonblocking',()=>{
  const disabled={enabled:false,minimumVersionCode:0,blockedVersionCodes:[]};
  for(const policy of ['invalid','null','[]','{}',
    {enabled:'true'}, {enabled:true,minimumVersionCode:-1},
    {enabled:true,minimumVersionCode:null},
    {enabled:true,blockedVersionCodes:null},
    {enabled:true,minimumVersionCode:169000.5},
    {enabled:true,minimumVersionCode:'169000'},
    {enabled:true,minimumVersionCode:2147483648},
    {enabled:true,blockedVersionCodes:['169001']},
    {enabled:true,blockedVersionCodes:[-1]},
    {enabled:true,blockedVersionCodes:{}},
    {enabled:true,blockedVersionCodes:Array(129).fill(169001)}
  ]){
    const value=typeof policy==='string'?policy:JSON.stringify(policy);
    assert.deepEqual(appConfig({ANDROID_UPDATE_POLICY:value}).androidUpdatePolicy,disabled);
  }
  assert.equal(appConfig({ANDROID_UPDATE_POLICY:JSON.stringify({enabled:true,blockedVersionCodes:Array(128).fill(169001)})}).androidUpdatePolicy.blockedVersionCodes.length,128);
});
test('Winter ends exclusively while other config policies can obtain a fresh lease afterwards',()=>{
  const end=Date.parse('2026-12-31T23:00:00Z');
  const env={WINTER_ENABLED:'true',WINTER_STARTS_AT:'2026-11-30T23:00:00Z',WINTER_ENDS_AT:'2026-12-31T23:00:00Z'};
  const before=appConfig(env,end-1);
  assert.equal(before.events.winter.enabled,true);assert.equal(Date.parse(before.expiresAt),end);
  for(const now of [end,end+1]){
    const after=appConfig(env,now);
    assert.equal(after.events.winter.enabled,false);
    assert.equal(after.events.winter.endsAt,'2026-12-31T23:00:00.000Z');
    assert.equal(Date.parse(after.expiresAt),now+6*3600000);
  }
});
