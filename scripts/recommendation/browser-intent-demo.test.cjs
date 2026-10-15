const {test}=require('node:test');
const assert=require('node:assert/strict');
const {isBehaviorPost,waitExpression,sessionHeader}=require('./browser-intent-demo.cjs');
test('CORS preflight and missing body must not be JSON parsed as event POST',()=>{
  assert.equal(isBehaviorPost({method:'OPTIONS',url:'http://localhost:48082/api/v1/events'}),false);
  assert.equal(isBehaviorPost({method:'POST',url:'http://localhost:48082/api/v1/events'}),false);
  assert.equal(isBehaviorPost({method:'POST',url:'http://localhost:48082/api/v1/events',postData:'{}'}),true);
});
test('wait serializes Boolean rather than a DOM object reference chain',()=>{
  assert.equal(waitExpression("document.querySelector('h1')"),"Boolean(document.querySelector('h1'))");
});
test('CDP header casing is not assumed',()=>{
  assert.equal(sessionHeader({'x-session-id':'session'}),'session');
  assert.equal(sessionHeader({'X-Session-Id':'session'}),'session');
});
