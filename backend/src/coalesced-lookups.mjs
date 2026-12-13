import {ServiceError} from './providers.mjs';

/** Share only simultaneous work; callers retain their own authentication/quota checks. */
export class CoalescedLookups {
  constructor(limit=16){this.limit=limit;this.pending=new Map();}
  run(key,work){
    const known=this.pending.get(key);if(known)return known;
    if(this.pending.size>=this.limit)throw new ServiceError(429,'rate_limited','Please wait before trying again');
    const task=Promise.resolve().then(work).finally(()=>{if(this.pending.get(key)===task)this.pending.delete(key);});
    this.pending.set(key,task);return task;
  }
}
