/** Internal Durable Object only: atomic token buckets and request/token replay prevention. */
export class Guard {
  constructor(ctx) { this.storage = ctx.storage; }
  async fetch(request) {
    const {capacity, windowMs, nonce} = await request.json();
    if (!Number.isInteger(capacity) || capacity < 1 || capacity > 10000 || !Number.isFinite(windowMs) || windowMs < 1000) return new Response(null,{status:400});
    const now = Date.now();
    const result = await this.storage.transaction(async tx => {
      const state = await tx.get('bucket') || {tokens:capacity,at:now,nonces:{}};
      state.tokens = Math.min(capacity,state.tokens+Math.max(0,now-state.at)*capacity/windowMs); state.at=now;
      for (const [key,expiry] of Object.entries(state.nonces)) if (expiry<=now) delete state.nonces[key];
      if (nonce && state.nonces[nonce]) return {status:409,wait:0};
      if (state.tokens < 1) return {status:429,wait:Math.ceil((1-state.tokens)*windowMs/capacity/1000)};
      state.tokens--;state.cleanupAt=now+Math.max(windowMs,60000)+1000;
      if (nonce) state.nonces[nonce]=now+60000;
      await tx.put('bucket',state);
      await tx.setAlarm(state.cleanupAt);
      return {status:200,wait:0};
    });
    return Response.json(result,{status:result.status,headers:{'Retry-After':String(result.wait)}});
  }
  async alarm() {
    await this.storage.transaction(async tx => {
      const state=await tx.get('bucket');
      if(state?.cleanupAt>Date.now())await tx.setAlarm(state.cleanupAt);
      else await tx.delete('bucket');
    });
  }
}
