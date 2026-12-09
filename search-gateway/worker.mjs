import {assist} from "./assist.mjs";
// No CORS, no client search API secret, no query logging, no content extraction.
const LIMIT=800;
const TOPICS=new Map([['general','general'],['news','news'],['media','general']]);
const HEADERS={'content-type':'application/json; charset=utf-8','cache-control':'no-store','x-content-type-options':'nosniff'};
const out=(status,body)=>new Response(JSON.stringify(body),{status,headers:HEADERS});
export default {fetch:(req,env)=>handle(req,env)};
export async function handle(req,env,upstream=fetch,now=new Date()){
  if(new URL(req.url).pathname==='/assist')return assist(req,env,now);
  if(new URL(req.url).pathname!=='/search')return out(404,{error:'not_found'});
  if(req.method!=='POST')return out(405,{error:'post_required'});
  if(env.PUBLIC_SEARCH_ENABLED!=='true'||!env.TAVILY_API_KEY||!env.QUOTA||!env.SEARCH_RATE)
    return out(503,{error:'not_configured'});
  if(!/^application\/x-www-form-urlencoded(?:;|$)/i.test(req.headers.get('content-type')||''))
    return out(415,{error:'form_required'});
  try{
    const raw=await bounded(req.body,4096);
    const form=new URLSearchParams(raw),query=(form.get('q')||'').trim();
    const topic=form.get('categories')||'general';
    if(!query||query.length>240||!TOPICS.has(topic)||form.get('format')!=='json'
       ||/[\u0000-\u001f\u007f]/.test(query))return out(400,{error:'invalid_search'});
    const key=req.headers.get('CF-Connecting-IP');
    if(!key)return out(403,{error:'edge_required'});
    if(!(await env.SEARCH_RATE.limit({key})).success)return out(429,{error:'rate_limit'});
    const month=now.toISOString().slice(0,7);
    const reserved=await env.QUOTA.prepare(
      'INSERT INTO search_quota(month,used) VALUES(?,1) ON CONFLICT(month) DO UPDATE SET used=used+1 WHERE used<? RETURNING used'
    ).bind(month,LIMIT).first();
    if(!reserved)return out(429,{error:'monthly_limit'});
    const search=await upstream('https://api.tavily.com/search',{
      method:'POST',redirect:'error',signal:AbortSignal.timeout(6500),
      headers:{'content-type':'application/json','authorization':'Bearer '+env.TAVILY_API_KEY},
      body:JSON.stringify({query,topic:TOPICS.get(topic),search_depth:'basic',max_results:10,auto_parameters:false,
        include_answer:false,include_raw_content:false,include_images:false,safe_search:true})
    });
    if(search.status===429)return out(429,{error:'provider_limit'});
    if(!search.ok)return out(502,{error:'provider_unavailable'});
    const payload=JSON.parse(await bounded(search.body,256*1024));
    if(!Array.isArray(payload.results))return out(502,{error:'unexpected_provider_response'});
    return out(200,{provider:'Tavily',results:normalize(payload.results)});
  }catch(e){return e instanceof RangeError?out(413,{error:'body_too_large'}):out(502,{error:'search_unavailable'});}
}
function normalize(items){
  const results=[],seen=new Set();
  for(const row of items.slice(0,40)){
    try{
      const url=new URL(row.url);
      if(url.protocol!=='https:'||url.username||url.password||url.href.length>2048||seen.has(url.href))continue;
      seen.add(url.href);
      results.push({url:url.href,title:plain(row.title,150)||url.hostname,content:plain(row.content,240)});
      if(results.length===10)break;
    }catch{}
  }
  return results;
}
function plain(value,n){return typeof value==='string'?value.replace(/[\u0000-\u001f\u007f]/g,' ').slice(0,n).trim():'';}
async function bounded(stream,max){
  if(!stream)return '';
  const reader=stream.getReader(),decode=new TextDecoder('utf-8',{fatal:true});
  let text='',bytes=0;
  try{
    for(;;){
      const {value,done}=await reader.read();if(done)break;
      bytes+=value.byteLength;
      if(bytes>max){await reader.cancel();throw new RangeError('Limit');}
      text+=decode.decode(value,{stream:true});
    }
    return text+decode.decode();
  }finally{reader.releaseLock();}
}
