// Draws the tables listed in T; the page then adds the relations with link(...)
// and calls legend(). Shared by the database diagrams.
const c=document.getElementById("c");
for(const [n,t] of Object.entries(T)){const d=document.createElement("div");d.className="t"+(t.ref?" ref":"")+(t.lone?" lone":"");d.id="t-"+n;d.style.left=t.x+"px";d.style.top=t.y+"px";
 let h=`<h>${n}</h>`;for(const [col,k] of t.cols){h+=`<div class="r" id="r-${n}-${col.split(",")[0]}"><span class="n">${col}</span>${(k||"").split(" ").filter(Boolean).map(x=>`<span class="k ${x}">${x}</span>`).join("")}</div>`}
 if(t.note)h+=`<div class="note">${t.note}</div>`;d.innerHTML=h;c.appendChild(d)}
const o=c.getBoundingClientRect();
const B=n=>{const r=document.getElementById("t-"+n).getBoundingClientRect();return{l:r.left-o.left,r:r.right-o.left,t:r.top-o.top,b:r.bottom-o.top}};
const Y=(n,col)=>{const r=document.getElementById(`r-${n}-${col}`).getBoundingClientRect();return (r.top+r.bottom)/2-o.top};
const NS="http://www.w3.org/2000/svg",s=document.getElementById("s"),INK="#7d6a5a";
function el(tag,a,parent=s){const e=document.createElementNS(NS,tag);for(const k in a)e.setAttribute(k,a[k]);parent.appendChild(e);return e}
function line(x1,y1,x2,y2,g){el("line",{x1,y1,x2,y2,stroke:INK,"stroke-width":1.6},g)}
function end(P,u,kind,g=s){ // P on the box edge, u: unit vector pointing away from the box
 const v=[-u[1],u[0]],at=d=>[P[0]+u[0]*d,P[1]+u[1]*d],bar=d=>{const q=at(d);line(q[0]+v[0]*7,q[1]+v[1]*7,q[0]-v[0]*7,q[1]-v[1]*7,g)},
 circ=d=>{const q=at(d);el("circle",{cx:q[0],cy:q[1],r:4.5,fill:"#fff",stroke:INK,"stroke-width":1.6},g)},
 crow=()=>{const q=at(13);line(P[0]+v[0]*8,P[1]+v[1]*8,q[0],q[1],g);line(P[0]-v[0]*8,P[1]-v[1]*8,q[0],q[1],g)};
 if(kind==="one"){bar(7);bar(13)} if(kind==="zeroOne"){bar(7);circ(18)}
 if(kind==="oneMany"){crow();bar(17)} if(kind==="zeroMany"){crow();circ(21)}
}
function link(pts,from,to){
 let d=`M${pts[0]}`;const R=7;
 for(let i=1;i<pts.length-1;i++){const [a,b,n]=[pts[i-1],pts[i],pts[i+1]];
  const u1=[Math.sign(b[0]-a[0]),Math.sign(b[1]-a[1])],u2=[Math.sign(n[0]-b[0]),Math.sign(n[1]-b[1])];
  d+=` L${b[0]-u1[0]*R},${b[1]-u1[1]*R} Q${b} ${b[0]+u2[0]*R},${b[1]+u2[1]*R}`}
 d+=` L${pts.at(-1)}`;el("path",{d,fill:"none",stroke:INK,"stroke-width":1.6});
 const dir=(p,q)=>{const dx=q[0]-p[0],dy=q[1]-p[1],m=Math.hypot(dx,dy);return[dx/m,dy/m]};
 end(pts[0],dir(pts[0],pts[1]),from);end(pts.at(-1),dir(pts.at(-1),pts.at(-2)),to);
}
const b=Object.fromEntries(Object.keys(T).map(n=>[n,B(n)]));
const lab=(x,y,t)=>{const e=el("text",{x,y,"font-size":12,fill:"#8a7765","font-style":"italic"});e.textContent=t};
function legend(){
const lg=document.getElementById("legend");
for(const [k,t] of [["one","exactly one"],["zeroOne","zero or one"],["oneMany","one or many"],["zeroMany","zero or many"]]){
 const sp=document.createElement("span");const sv=document.createElementNS(NS,"svg");sv.setAttribute("width",44);sv.setAttribute("height",20);
 el("line",{x1:0,y1:10,x2:44,y2:10,stroke:INK,"stroke-width":1.6},sv);end([44,10],[-1,0],k,sv);sp.appendChild(sv);sp.append(t);lg.appendChild(sp)}
for(const [k,t] of [["PK","primary key"],["FK","foreign key"],["UK","unique"]]){const sp=document.createElement("span");sp.innerHTML=`<span class="k ${k}" style="margin:0">${k}</span>${t}`;lg.appendChild(sp)}
window.done=1;
}
