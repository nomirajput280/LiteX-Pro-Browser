const headers={'content-type':'application/json; charset=utf-8','cache-control':'no-store','x-content-type-options':'nosniff'};
const send=(status,data)=>new Response(JSON.stringify(data),{status,headers});
export async function assist(request,env,now=new Date()){
  if(request.method!=='POST')return send(405,{error:'post_required'});
  if(env.ASSIST_ENABLED!=='true'||!env.AIMARKAZ_PRIVATE||!env.QUOTA||!env.ASSIST_RATE)
    return send(503,{error:'not_configured'});
  if(!/^application\/json(?:;|$)/i.test(request.headers.get('content-type')||''))return send(415,{error:'json_required'});
  let body;
  try{body=await read(request.body,4096);}catch{return send(400,{error:'invalid_request'});}
  const query=typeof body?.query==='string'?body.query.trim():'';
  if(!query||query.length>240||/[\u0000-\u001f\u007f]/.test(query))return send(400,{error:'invalid_query'});
  const edgeIp=request.headers.get('CF-Connecting-IP');
  if(!edgeIp)return send(403,{error:'edge_required'});
  try{
    if(!(await env.ASSIST_RATE.limit({key:edgeIp})).success)return send(429,{error:'rate_limit'});
    const key='assist-'+now.toISOString().slice(0,7);
    const slot=await env.QUOTA.prepare(
      'INSERT INTO search_quota(month,used) VALUES(?,1) ON CONFLICT(month) DO UPDATE SET used=used+1 WHERE used<? RETURNING used'
    ).bind(key,200).first();
    if(!slot)return send(429,{error:'monthly_limit'});
    // This is a proposed private Service Binding contract, not a public production URL.
    const response=await env.AIMARKAZ_PRIVATE.fetch('https://private-ai-markaz.internal/nexus-query-suggestions',{
      method:'POST',redirect:'error',signal:AbortSignal.timeout(5500),
      headers:{'content-type':'application/json'},
      body:JSON.stringify({query,limit:3})
    });
    if(!response.ok)return send(502,{error:'assistant_unavailable'});
    const data=await read(response.body,16384);
    if(!Array.isArray(data?.suggestions))return send(502,{error:'assistant_unavailable'});
    const suggestions=[],seen=new Set([query.toLowerCase()]);
    for(const raw of data.suggestions.slice(0,16)){
      if(typeof raw!=='string')continue;
      const term=raw.trim(),low=term.toLowerCase();
      if(!term||term.length>100||/[<>\u0000-\u001f\u007f]/.test(term)||term.includes('://')||seen.has(low))continue;
      seen.add(low);suggestions.push(term);
      if(suggestions.length===3)break;
    }
    return send(200,{suggestions});
  }catch{return send(502,{error:'assistant_unavailable'});}
}
async function read(stream,max){
  if(!stream)throw Error('empty');
  const reader=stream.getReader(),d=new TextDecoder('utf-8',{fatal:true});let out='',n=0;
  try{for(;;){
    const {value,done}=await reader.read();if(done)break;
    n+=value.byteLength;if(n>max){await reader.cancel();throw Error('limit');}
    out+=d.decode(value,{stream:true});
  }return JSON.parse(out+d.decode());}finally{reader.releaseLock();}
}
