import {HandLandmarker,FilesetResolver} from './vision_bundle.mjs';
function euro(){let x,d=0,t0;const al=(c,dt)=>1/(1+1/(6.283*c*dt));return(v,t)=>{if(x===undefined){t0=t;return x=v}
 const dt=Math.max(.001,(t-t0)/1000);t0=t;d+=((v-x)/dt-d)*al(1.5,dt);return x+=(v-x)*al(1.1+12*Math.abs(d),dt)}}
const dist=(a,b)=>Math.hypot(a.x-b.x,a.y-b.y,a.z-b.z);
const cos=(a,b,c,d)=>{const u=[b.x-a.x,b.y-a.y,b.z-a.z],q=[d.x-c.x,d.y-c.y,d.z-c.z];return(u[0]*q[0]+u[1]*q[1]+u[2]*q[2])/(Math.hypot(...u)*Math.hypot(...q)||1)};
export async function track(cb){
 const v=document.createElement('video');v.muted=true;v.playsInline=true;v.style.cssText='position:fixed;width:2px;height:2px;opacity:.01';document.body.append(v);
 v.srcObject=await navigator.mediaDevices.getUserMedia({video:{facingMode:'user',width:640,height:480,frameRate:{ideal:60}}});await v.play();
 const f=await FilesetResolver.forVisionTasks('./wasm');
 const make=delegate=>HandLandmarker.createFromOptions(f,{baseOptions:{modelAssetPath:'./hand.task',delegate},runningMode:'VIDEO',numHands:1,minHandDetectionConfidence:.55,minHandPresenceConfidence:.55,minTrackingConfidence:.55});
 const hl=await make('GPU').catch(()=>make('CPU'));
 const F=[euro(),euro(),euro(),euro()],c=a=>Math.max(0,Math.min(1,(a-.5)*1.7+.5));
 let last=-1,up=[false,false,false,false],pin=false,votes=[],g='',lost=0,prev;
 setInterval(()=>{if(v.currentTime==last)return;last=v.currentTime;
  const t=performance.now(),r=hl.detectForVideo(v,t),h=r.landmarks[0];
  if(!h){if(++lost>6){g='';votes=[];pin=false;prev=0;cb(null)}return}lost=0;
  const w=r.worldLandmarks[0],palm=dist(w[0],w[9]);
  // each finger has two thresholds, so a half-bent finger does not flicker
  up=up.map((was,i)=>{const m=5+i*4,s=(cos(w[0],w[m],w[m+1],w[m+3])+cos(w[m],w[m+1],w[m+1],w[m+3]))/2,far=dist(w[m+3],w[0])/dist(w[m+1],w[0]);return was?s>.25&&far>.98:s>.65&&far>1.12});
  const gap=dist(w[4],w[8])/palm;pin=gap<(pin?.5:.27)&&dist(w[8],w[0])>palm*1.15;
  const [a,b,d,e]=up,k=a+b+d+e;
  const raw=pin?'pinch':k==0?'fist':a&&e&&!b&&!d?'rock':a&&b&&!d&&!e?'two':a&&k==1?'point':k>=4?'open':'';
  votes.push(raw);if(votes.length>5)votes.shift();
  if(raw&&votes.filter(x=>x==raw).length>=3)g=raw;
  const p=g=='pinch'?{x:(h[4].x+h[8].x)/2,y:(h[4].y+h[8].y)/2}:h[8];
  let x=F[0](c(1-p.x),t),y=F[1](c(p.y),t);const now={x,y,t};
  if(prev){const l=Math.min(.6,35/Math.max(1,t-prev.t));x=Math.max(0,Math.min(1,x+(x-prev.x)*l));y=Math.max(0,Math.min(1,y+(y-prev.y)*l))}
  const fps=prev?Math.round(1000/(t-prev.t)):0;prev=now;
  cb({g,raw,up,fps,lm:h,x,y,mx:F[2](c(1-h[9].x),t),my:F[3](c(h[9].y),t),size:Math.hypot(h[0].x-h[9].x,h[0].y-h[9].y),angle:Math.atan2(h[9].y-h[0].y,h[0].x-h[9].x)});
 },12);
}
