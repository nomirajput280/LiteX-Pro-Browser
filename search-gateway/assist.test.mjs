import test from 'node:test';
import assert from 'node:assert/strict';
import {assist} from './assist.mjs';
import {handle} from './worker.mjs';
const req=(body={query:'Sultan Fateh episode 92',history:['private'],token:'no'})=>new Request('https://search.aimarkaz.xyz/assist',{method:'POST',headers:{'content-type':'application/json','CF-Connecting-IP':'192.0.2.7'},body:JSON.stringify(body)});
const env={ASSIST_ENABLED:'true',
 ASSIST_RATE:{limit:async()=>({success:true})},
 QUOTA:{prepare:()=>({bind:(key,limit)=>({first:async()=>{assert.match(key,/^assist-/);assert.equal(limit,200);return {used:1};}})})},
 AIMARKAZ_PRIVATE:{fetch:async(url,opts)=>{
   assert.match(url,/^https:\/\/private-ai-markaz\.internal\//);
   assert.deepEqual(JSON.parse(opts.body),{query:'Sultan Fateh episode 92',limit:3});
   return Response.json({suggestions:['Sultan Fateh episode 92','Mehmed Fetihler Sultanı 92 TRT','https://invalid.test','<b>bad</b>','TRT 1 episode 92']});
 }}};
test('no consent call is made by search endpoint or disabled assist',async()=>{
 let calls=0;const blocked={...env,ASSIST_ENABLED:'false',AIMARKAZ_PRIVATE:{fetch(){calls++;}}};
 assert.equal((await handle(req(),blocked)).status,503);
 assert.equal((await handle(new Request('https://search.aimarkaz.xyz/search'),env)).status,405);
 assert.equal(calls,0);
});
test('only the current query is forwarded, returned terms have no links',async()=>{
 const response=await assist(req(),env);
 assert.equal(response.status,200);
 assert.deepEqual(await response.json(),{suggestions:['Mehmed Fetihler Sultanı 92 TRT','TRT 1 episode 92']});
});
test('rate limit and provider errors fail independently',async()=>{
 assert.equal((await assist(req(),{...env,ASSIST_RATE:{limit:async()=>({success:false})}})).status,429);
 assert.equal((await assist(req(),{...env,AIMARKAZ_PRIVATE:{fetch:async()=>new Response(null,{status:500})}})).status,502);
});
