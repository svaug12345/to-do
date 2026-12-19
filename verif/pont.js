// Faux classeur + vrai Code.gs, derrière un petit serveur qui redirige comme Google (302)
const fs=require('fs'),vm=require('vm'),http=require('http'),crypto=require('crypto');
const tabs={};
function Sheet(){const g=[];const S={g,getLastRow(){for(let i=g.length;i>0;i--)if((g[i-1]||[]).some(v=>v!==''&&v!=null))return i;return 0},
 getRange(r,c,n=1,w=1){const R={
  getDisplayValues:()=>Array.from({length:n},(_,i)=>Array.from({length:w},(_,j)=>{const v=(g[r-1+i]||[])[c-1+j];return v===true?'TRUE':v===false?'FALSE':v==null?'':String(v)})),
  setValues(v){if(v.length!==n||v[0].length!==w)throw Error('dim');v.forEach((row,i)=>row.forEach((x,j)=>{(g[r-1+i]=g[r-1+i]||[])[c-1+j]=typeof x==='string'&&x[0]==="'"?x.slice(1):x}))},
  clearContent(){for(let i=0;i<n;i++)for(let j=0;j<w;j++)if(g[r-1+i])g[r-1+i][c-1+j]=''},
  setNumberFormat(){},setDataValidation(){},clearDataValidations(){}};return R}};return S}
const ctx={SpreadsheetApp:{getActiveSpreadsheet:()=>({getSheetByName:n=>tabs[n],insertSheet:n=>tabs[n]=Sheet()}),newDataValidation:()=>({requireCheckbox:()=>({build(){}})})},
 LockService:{getScriptLock:()=>({waitLock(){},releaseLock(){}})},Utilities:{getUuid:()=>crypto.randomUUID()},
 ContentService:{MimeType:{JSON:1},createTextOutput:t=>({t,setMimeType(){return this}})},console};
vm.createContext(ctx);vm.runInContext(fs.readFileSync(__dirname+'/../google/Code.gs','utf8'),ctx);
const post=ops=>JSON.parse(ctx.doPost({postData:{contents:JSON.stringify({ops})}}).t);
module.exports={post,tabs};
if(require.main===module){let last='';http.createServer((q,s)=>{let b='';q.on('data',d=>b+=d).on('end',()=>{
 if(q.url==='/append'){const a=JSON.parse(b);post([]);const g=tabs['Tâches'].g;g[tabs['Tâches'].getLastRow()]=a;return s.end('ok')}
 if(q.url==='/dump')return s.end(JSON.stringify({t:tabs['Tâches']&&tabs['Tâches'].g,l:tabs['Listes']&&tabs['Listes'].g}));
 if(q.method==='POST'){last=ctx.doPost({postData:{contents:b}}).t;s.writeHead(302,{Location:`http://${q.headers.host}/echo`});return s.end()}
 s.end(q.url==='/echo'?last:'')})}).listen(8787)}
