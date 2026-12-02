import {readFileSync} from 'node:fs';
try {
  const key=readFileSync(process.env.ORIGIN_SECRET_FILE,'utf8').trim();
  const r=await fetch('http://127.0.0.1:'+String(process.env.PORT||8788)+'/health',{headers:{'X-VV-Origin-Secret':key},signal:AbortSignal.timeout(3000)});
  process.exitCode=r.ok?0:1;await r.body?.cancel();
}catch{process.exitCode=1;}
