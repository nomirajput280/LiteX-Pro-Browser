import test from 'node:test';
import assert from 'node:assert/strict';
import {handle} from './worker.mjs';
const env={PUBLIC_SEARCH_ENABLED:'true',TAVILY_API_KEY:'dummy',SEARCH_RATE:{limit:async()=>({success:true})},
 QUOTA:{prepare:(sql)=>({bind:(month,limit)=>({first:async()=>{assert.match(sql,/used<\?/);assert.equal(limit,800);assert.equal(month,'2026-12');return {used:1};}})})}};
const req=(data='format=json&categories=media&q=episode+92')=>new Request('https://search.example.com/search',{
 method:'POST',headers:{'content-type':'application/x-www-form-urlencoded','CF-Connecting-IP':'192.0.2.1'},body:data});
const now=new Date('2026-12-09T00:00:00Z');
const fail=()=>assert.fail('Provider should not be called');
test('media query returns normal HTTPS results and hides secret and non-web URLs',async()=>{
 const r=await handle(req(),env,async(u,o)=>{
  assert.equal(u,'https://api.tavily.com/search');assert.equal(o.headers.authorization,'Bearer dummy');
  assert.deepEqual([JSON.parse(o.body).query,JSON.parse(o.body).topic,JSON.parse(o.body).safe_search],['episode 92','general',true]);
  return Response.json({results:[{url:'https://example.com/92',title:'Official episode',content:'Video page'},
   {url:'javascript:alert(1)'},{url:'https://name:pass@example.com/'},{url:'https://example.com/92'}]});
 },now);
 assert.equal(r.status,200);assert.equal(r.headers.get('cache-control'),'no-store');
 assert.deepEqual(await r.json(),{provider:'Tavily',results:[{url:'https://example.com/92',title:'Official episode',content:'Video page'}]});
});
test('disabled, invalid category, edge rate limits and global exhaustion are closed',async()=>{
 assert.equal((await handle(req(),{...env,PUBLIC_SEARCH_ENABLED:'false'},fail,now)).status,503);
 assert.equal((await handle(req('format=json&categories=notallowed&q=test'),env,fail,now)).status,400);
 assert.equal((await handle(req(),{...env,SEARCH_RATE:{limit:async()=>({success:false})}},fail,now)).status,429);
 assert.equal((await handle(req(),{...env,QUOTA:{prepare:()=>({bind:()=>({first:async()=>null})})}},fail,now)).status,429);
});
test('news mode stays news and large requests and 429 are handled',async()=>{
 assert.equal((await handle(req('format=json&categories=news&q=test'),env,async(_,o)=>{
  assert.equal(JSON.parse(o.body).topic,'news');
  return new Response('',{status:429});
 },now)).status,429);
 assert.equal((await handle(req('format=json&q='+'x'.repeat(5000)),env,fail,now)).status,413);
});
