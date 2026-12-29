import {HandLandmarker,FilesetResolver} from './vision_bundle.mjs';
function euro(){let x,d=0,t0;const al=(c,dt)=>1/(1+1/(6.283*c*dt));return(v,t)=>{if(x===undefined){t0=t;return x=v}
 const dt=Math.max(.001,(t-t0)/1000);t0=t;d+=((v-x)/dt-d)*al(1,dt);return x+=(v-x)*al(1.4+9*Math.abs(d),dt)}}
const dist=(a,b)=>Math.hypot(a.x-b.x,a.y-b.y,(a.z||0)-(b.z||0));
export async function track(cb){
 const v=document.createElement('video');v.muted=true;v.playsInline=true;v.style.cssText='position:fixed;width:1px;height:1px;opacity:0';document.body.append(v);
 v.srcObject=await navigator.mediaDevices.getUserMedia({video:{facingMode:'user',width:640,height:480,frameRate:30}});await v.play();
 const f=await FilesetResolver.forVisionTasks('./wasm');
 const make=delegate=>HandLandmarker.createFromOptions(f,{baseOptions:{modelAssetPath:'./hand.task',delegate},runningMode:'VIDEO',numHands:1,minHandDetectionConfidence:.6,minTrackingConfidence:.6});
 const hl=await make('GPU').catch(()=>make('CPU'));
 const F=[euro(),euro(),euro(),euro()],c=a=>Math.max(0,Math.min(1,(a-.5)*1.6+.5));
 let last=-1,pin=false,seen='',n=0,g='',lost=0;
 setInterval(()=>{if(v.currentTime==last)return;last=v.currentTime;
  const t=performance.now(),r=hl.detectForVideo(v,t),h=r.landmarks[0];
  if(!h){if(++lost>5){g='';pin=false;cb(null)}return}lost=0;
  const w=r.worldLandmarks[0],palm=dist(w[0],w[9]);
  const up=[8,12,16,20].map(i=>{const a=w[i-3],b=w[i-2],e=w[i],u=[b.x-a.x,b.y-a.y,b.z-a.z],q=[e.x-b.x,e.y-b.y,e.z-b.z];return(u[0]*q[0]+u[1]*q[1]+u[2]*q[2])/(Math.hypot(...u)*Math.hypot(...q))>.5});
  const k=up.filter(x=>x).length;
  pin=dist(w[4],w[8])<palm*(pin?.55:.3)&&dist(w[8],w[0])>palm*1.15;
  const now=pin?'pinch':k==0?'fist':up[0]&&up[3]&&k==2?'rock':up[0]&&up[1]&&k==2?'two':up[0]&&k==1?'point':k==4?'open':'';
  if(now==seen)n++;else{seen=now;n=0}
  if(n>=1&&now)g=now;
  const p=pin?{x:(h[4].x+h[8].x)/2,y:(h[4].y+h[8].y)/2}:h[8];
  cb({g,x:F[0](c(1-p.x),t),y:F[1](c(p.y),t),mx:F[2](c(1-h[9].x),t),my:F[3](c(h[9].y),t),size:Math.hypot(h[0].x-h[9].x,h[0].y-h[9].y),angle:Math.atan2(h[9].y-h[0].y,h[0].x-h[9].x)});
 },33);
}
