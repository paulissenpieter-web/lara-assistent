// Haar armen, van schouder tot vingertoppen, als één ruimtelijke vorm. De geschilderde armen zijn uit haar tekening gehaald
// (zie lijf.py) en bij de schouder gaat de geschilderde huid over in deze vorm. De videochip rekent het per beeldpunt uit,
// in de kleuren van de gekozen stijl, met de schaduw van de armen op haar lichaam.
// Een houding zegt waar de pols is ten opzichte van de schouder, waar de vingers heen wijzen en waar de duim heen wijst:
// [pols x, y, z, vingers x, y, z, duim x, y, z, wijs, middel, ring, pink gebogen, duim naar buiten, vingers gespreid]
// x naar buiten, y naar beneden, z naar jou toe. De elleboog volgt daaruit, met een vaste lengte van boven- en onderarm.
const V = {
  weg: [26, 540, 60, -.05, 1, .15, -.45, .1, .9, .3, .34, .38, .42, .35, .2],
  open: [-28, 206, 165, -.72, -.4, .4, .55, -.6, .3, .16, .22, .28, .32, .55, .35],
  hoog: [-26, 118, 165, -.34, -.9, .2, -.3, .1, -.95, .12, .19, .27, .36, .55, .4],
  tel: [78, 66, 125, -.12, -.98, .15, -.55, .1, -.8, .04, 1.3, 1.4, 1.42, .1, 0],
  samen: [-92, 262, 165, -.92, -.3, .2, .1, -.95, .2, .22, .28, .33, .38, .45, .15],
};
// dik: schouder, spier bovenarm, elleboog, spier onderarm. Lengtes volgen echte verhoudingen: hand 1, onderarm 1,3, bovenarm 1,55.
// Optioneel: schaal vergroot de houdingen uit V, mouw is de lengte van de korte mouw, poot vervangt de vingers en vlak is dat van de tekening.
export const STIJL = {
  tekenfilm: {nr: 0, as: 392, maat: 1.2, schouder: [606, 760], lengte: [285, 245], dik: [45, 2, 30, 8], hoogte: 1280, plek: {
    kin: [-40, -6, 160, -.62, -.78, 0, .83, -.55, -.2, .1, 1.25, 1.4, 1.45, .3, 0], oor: [72, -168, 90, -.2, -.97, .1, -.6, .16, -.75, .2, .22, .27, .34, .4, .08], zwaai: [104, -30, 110, .1, -1, .05, -1, -.1, 0, .06, .05, .07, .12, .75, .65]}},
  aquarel: {nr: 1, as: 392, maat: 1.14, schouder: [622, 605], lengte: [300, 254], dik: [48, 1.5, 29, 8], hoogte: 1120, plek: {
    kin: [-88, -18, 150, -.62, -.78, 0, .83, -.55, -.2, .1, 1.25, 1.4, 1.45, .3, 0], oor: [6, -140, 120, -.3, -.95, .1, -.6, .16, -.75, .2, .22, .27, .34, .4, .08], zwaai: [44, -16, 140, .1, -1, .05, -1, -.1, 0, .06, .05, .07, .12, .75, .65]}},
  strip: {nr: 2, as: 384, maat: 1.72, schouder: [754, 836], lengte: [425, 365], dik: [66, 4, 45, 13], schaal: 1.5, mouw: 150, lijn: 5, vlak: [-112, -20, 992, 1420], plek: {
    kin: [-232, -10, 230, -.62, -.78, 0, .83, -.55, -.2, .1, 1.25, 1.4, 1.45, .3, 0], oor: [22, -300, 150, -.3, -.95, .1, -.6, .16, -.75, .2, .22, .27, .34, .4, .08], zwaai: [70, -90, 190, .1, -1, .05, -1, -.1, 0, .06, .05, .07, .12, .75, .65]}},
  kat: {nr: 3, as: 384, maat: 1.75, schouder: [590, 850], lengte: [165, 160], dik: [74, 4, 56, 6], schaal: 1, lijn: 11, pols: 27, vlak: [-96, 60, 960, 1120], poot: [[-29, -36, 14, 15, 15], [-10, -46, 15, 16.5, 16], [11, -46, 15, 16.5, 16], [29, -36, 14, 15, 15]], plek: {
    weg: [-40, 290, 90, -.05, 1, .2, -.9, .1, .3, 0, 0, 0, 0, 0, 0], open: [30, 10, 215, -.12, -.93, .3, -.9, .1, -.3, 0, 0, 0, 0, 0, .4], hoog: [20, -90, 200, -.1, -.97, .2, -.9, .1, -.3, 0, 0, 0, 0, 0, .4], tel: [40, -60, 205, .1, -.97, .2, -.9, .1, -.3, 0, 0, 0, 0, 0, .1],
    samen: [-112, 30, 205, -.35, -.85, .3, -.8, .3, .3, 0, 0, 0, 0, 0, 0], kin: [-128, -78, 215, -.45, -.88, .1, -.8, .3, .2, 0, 0, 0, 0, 0, 0], oor: [92, -190, 150, .12, -.98, .1, -.9, -.1, -.2, 0, 0, 0, 0, 0, .1], zwaai: [120, -120, 170, .1, -1, .1, -1, -.1, 0, 0, 0, 0, 0, 0, .6]}},
};
const HOEK = `attribute vec2 p; uniform highp vec4 uVak; uniform vec2 uSchaal, uPlek; varying vec2 v; void main(){ v=mix(uVak.xy,uVak.zw,p); vec2 q=v*uSchaal+uPlek; gl_Position=vec4(q.x*2.-1.,1.-q.y*2.,0.,1.); }`;
const HUID = `precision highp float; varying vec2 v; uniform vec4 uVak, uV[16], uD[4], uM[5], uS, uE, uA[4], uBol; uniform vec2 uSpier; uniform vec3 uN[5], uTop[5], uRicht[5]; uniform vec2 uLijfMaat, uLijfPlek; uniform float uMouw, uZicht; uniform sampler2D uLijf; uniform float uMaat, uPunt, uStijl, uLijn, uZ, uK;
float bot(vec3 p, vec4 a, vec4 b){ vec3 d=b.xyz-a.xyz, q=p-a.xyz; float h=clamp(dot(q,d)/max(dot(d,d),.01),0.,1.); return length(q-h*d)-mix(a.w,b.w,h); }
// Een bot met spier errond: s is hoeveel dikker, g waar de spier zit (1 midden, 2 dicht bij het begin).
float spier(vec3 p, vec4 a, vec4 b, float s, float g){ vec3 d=b.xyz-a.xyz, q=p-a.xyz; float h=clamp(dot(q,d)/max(dot(d,d),.01),0.,1.), r=1.-h; return length(q-h*d)-mix(a.w,b.w,h)-s*(g>1.5?6.75*h*r*r:4.*h*r); }
float vloei(float a, float b, float k){ float h=max(k-abs(a-b),0.)/k; return min(a,b)-h*h*k*.25; }
float echt; // afstand zonder de grove schatting voor een verre hand
float hand(vec3 p){
  float m=uMaat, o=vloei(spier(p,uA[0],uA[1],uSpier.y,2.),spier(p,uA[2],uA[3],uSpier.y,2.),12.), arm=vloei(spier(p,uS,uE,uSpier.x,1.),o,8.), ver=length(p-uBol.xyz)-uBol.w; if(ver>30.){ echt=arm; return min(arm,ver-8.); }
  float h=bot(p,uM[0],uV[0]); h=vloei(h,bot(p,uM[1],uV[4]),14.*m); h=vloei(h,bot(p,uM[2],uV[8]),14.*m); h=vloei(h,bot(p,uM[3],uV[12]),14.*m);
  h=vloei(h,bot(p,uD[0],uD[1]),15.*m); h=vloei(h,bot(p,uM[4],uM[4]),12.*m); h=vloei(h,arm,30.*m*clamp(1.-ver/30.,.02,1.));
  float d=h;
  // Elke vinger vloeit over in de palm, maar niet in de vinger ernaast.
  for(int i=0;i<4;i++){ vec4 a=uV[i*4],b=uV[i*4+1],c=uV[i*4+2],e=uV[i*4+3]; float f=vloei(vloei(bot(p,a,b),bot(p,b,c),2.*m),bot(p,c,e),2.*m); d=min(d,vloei(h,f,7.*m)); }
  float t=vloei(bot(p,uD[1],uD[2]),bot(p,uD[2],uD[3]),3.*m); echt=min(d,vloei(h,t,11.*m)); return echt; }
float korrel(vec2 p){ return fract(sin(dot(p,vec2(12.9898,78.233)))*43758.5453); }
float wolk(vec2 p){ vec2 i=floor(p),f=fract(p); f=f*f*(3.-2.*f); return mix(mix(korrel(i),korrel(i+vec2(1,0)),f.x),mix(korrel(i+vec2(0,1)),korrel(i+vec2(1,1)),f.x),f.y); }
// Schaduw van de arm op haar lichaam, zodat arm en lichaam samen in dezelfde ruimte staan.
float lijfschaduw(vec2 q){ vec3 r=normalize(vec3(.10*uK,-.34,.93)), o=vec3(q,-34.); float s=1., t=8., eerder=1e10; for(int i=0;i<24;i++){ float d=hand(o+r*t), e=echt; if(e<.5){ s=0.; break; } float y=min(e*e/(2.*eerder),e*.99), g=sqrt(e*e-y*y); s=min(s,3.2*g/max(1.,t-y)); eerder=e; t+=clamp(d*.75,5.,60.); if(t>330.) break; } s=clamp(s,0.,1.); s=s*s*(3.-2.*s); return 1.-clamp(s,0.,1.); }
void main(){
  float stof=0., z=uZ, dicht=1e3, zd=z, vorig=1e3, lijn=uLijn*(.55+.75*wolk(v*.03+7.)); vec3 p;
  // Vacht: haartjes langs de rand, die met de poot meebewegen.
  vec2 haar=normalize(uM[2].xy-uE.xy+.01), hq=vec2(dot(v-uE.xy,haar),dot(v-uE.xy,vec2(-haar.y,haar.x))); if(uStijl>2.5) lijn=uLijn*(.12+1.1*wolk(vec2(hq.x*.26-abs(hq.y)*.2,hq.y*.05)+3.)); bool raak=false, zoom=false;
  for(int i=0;i<60;i++){ p=vec3(v,z); float d=hand(p); if(d<dicht){ dicht=d; zd=z; } if(d<.25){ raak=true; break; }
    // Rakelings langs een rand: dat is de inktlijn, ook waar een vinger of arm voor zichzelf komt.
    if(uLijn>0.&&uStijl<2.5&&vorig<lijn&&d>vorig+.02){ zoom=true; break; } vorig=d; z-=d*.92; if(z<-100.) break; }
  vec2 lq=(v-uLijfPlek)/uLijfMaat; vec4 lijf=texture2D(uLijf,lq); if(lq.x<0.||lq.x>1.||lq.y<0.||lq.y>1.) lijf=vec4(0.);
  float rand=raak||zoom?1.:clamp((lijn+uPunt-dicht)/uPunt,0.,1.); p=vec3(v,raak?z:zd);
  float buiten=uLijn>0.&&!raak?1.:0.;
  // Bij de schouder gaat de geschilderde huid over in de arm.
  float bu=spier(p,uS,uE,uSpier.x,1.), bo=min(spier(p,uA[0],uA[1],uSpier.y,2.),spier(p,uA[2],uA[3],uSpier.y,2.)); vec3 as=normalize(uE.xyz-uS.xyz); float langs=dot(p-uS.xyz,as), boven=1.-smoothstep(1.,9.,bu), bij=distance(p,uBol.xyz)<uBol.w?0.:boven*step(bu,bo+2.);
  rand*=mix(1.,smoothstep(-16.,18.,max(langs,v.y-uS.y)),bij);
  // Haar dat over haar schouder valt, blijft voor de bovenarm.
  if(uStijl>1.5&&uStijl<2.5&&uK>0.) rand*=1.-smoothstep(.34,.16,max(lijf.r,lijf.g))*step(.6,lijf.a)*step(v.x,706.)*step(620.,v.x)*step(v.y,945.)*step(bu,bo);
  // Een poot komt uit de vacht tevoorschijn en verdwijnt er weer in.
  if(uStijl>2.5) rand*=smoothstep(-5.,85.,dot(p-uE.xyz,normalize(uBol.xyz-uE.xyz)))*uZicht*mix(1.,smoothstep(-2.,8.,bu-bo),step(uBol.w,distance(p,uBol.xyz)));
  if(uStijl>.5&&uStijl<1.5&&uK<0.) rand*=1.-bij*smoothstep(.62,.35,max(lijf.r,lijf.g)/max(lijf.a,.01))*step(.4,lijf.a)*step(150.,v.x)*step(v.y,800.);
  vec2 r0=min(v-uVak.xy,uVak.zw-v); float rondom=smoothstep(0.,50.,r0.x)*smoothstep(0.,60.,uVak.w-v.y);
  float sch0=rand<1.&&lijf.a>.02?lijfschaduw(v)*lijf.a*(uStijl<.5?.27:uStijl<1.5?.18:uStijl<2.5?.34:.30)*smoothstep(uS.w,uS.w*2.1,distance(v,uS.xy))*rondom*uZicht:0.;
  vec3 schk=uStijl<.5?vec3(.13,.035,.02):uStijl<1.5?vec3(.36,.24,.20):uStijl<2.5?vec3(.05,.10,.12):vec3(.28,.09,.02);
  if(rand<=0.){ if(sch0<=.004) discard; gl_FragColor=vec4(schk*sch0,sch0); return; }
  vec2 e=vec2(.9,0.); float d0=hand(p); vec3 n=normalize(vec3(hand(p+e.xyy)-d0,hand(p+e.yxy)-d0,hand(p+e.yyx)-d0));
  // Hoe diep het punt in een plooi ligt, bijvoorbeeld tussen twee vingers.
  float ao=clamp(hand(p+n*7.*uMaat)/(7.*uMaat),0.,1.)*.55+clamp(hand(p+n*16.*uMaat)/(16.*uMaat),0.,1.)*.45;
  vec3 licht=normalize(vec3(.24*uK,-.42,.9)); float s=1.; { float t=5.*uMaat; for(int i=0;i<9;i++){ float d=hand(p+licht*t); s=min(s,7.*d/t); if(s<.02) break; t+=max(d,3.*uMaat); if(t>130.*uMaat) break; } } s=clamp(s,0.,1.);
  if(uStijl>2.5){ float midden=1.-smoothstep(34.,48.,distance(p,uM[2].xyz)/uMaat); ao=max(ao,midden); s=max(s,midden); }  // de rug van een poot is effen
  float dif=clamp(dot(n,licht),0.,1.), kant=1.-clamp(n.z,0.,1.);
  // Kootjes: een lichte plooi bij elk gewricht. Nagels: aan de rugkant van elke top.
  float plooi=0.; for(int i=0;i<4;i++) for(int j=1;j<3;j++){ vec4 a=uV[i*4+j]; vec3 q=p-a.xyz; if(length(q)<a.w*1.35){ vec3 r=normalize(uV[i*4+j+1].xyz-uV[i*4+j-1].xyz); float x=dot(q,r)/uMaat; float b=dot(n,uN[i]); plooi=max(plooi,exp(-x*x*.4)*smoothstep(.55,.95,abs(b))*(1.-.3*step(0.,-b))); } }
  float nagel=0., nrand=0.; for(int i=0;i<5;i++){ vec3 q=(p-uTop[i])/uMaat; float l=dot(q,uRicht[i]), o=dot(n,uN[i]); vec3 zij=cross(uRicht[i],uN[i]); float b=dot(q,zij), r=length(vec2(l/7.4,b/(i==4?6.1:5.1))); if(dot(q,q)<130. && o>.12 && abs(dot(q,uN[i]))<4.5){ nagel=max(nagel,1.-smoothstep(.86,1.,r)); nrand=max(nrand,smoothstep(.8,.98,r)*(1.-smoothstep(1.,1.22,r))); } }
  vec3 kl; float k=wolk(v*.09)*.6+wolk(v*.31)*.4;
  if(uStijl<.5){
    float l=smoothstep(.02,.8,dif*mix(.45,1.,s)+.12*n.z); kl=mix(vec3(.70,.33,.225),vec3(.895,.565,.425),l); kl=mix(kl,vec3(.945,.655,.50),smoothstep(.62,1.,dif*s)*.75);
    kl*=mix(.66,1.,smoothstep(.1,.95,ao)); kl=mix(kl,kl*vec3(.80,.66,.60),plooi*.34*(1.-nagel));
    kl=mix(kl,vec3(.80,.40,.33),(1.-ao)*.25+smoothstep(.55,1.,kant)*.18);
    kl=mix(kl,vec3(.985,.775,.45),smoothstep(.62,.93,kant)*smoothstep(.15,.6,n.x*uK-n.y*.45)*.8);
    kl=mix(kl,mix(vec3(.93,.66,.58),vec3(1.,.86,.80),smoothstep(.35,.95,dif)),nagel*.85); kl=mix(kl,vec3(.66,.33,.25),nrand*.45);
    kl=mix(kl,vec3(.50,.215,.15),smoothstep(.86,1.,kant)*.5*(1.-smoothstep(.1,.5,n.x*uK-n.y*.5))); kl+=(korrel(floor(v*1.1))-.5)*.022;
  } else if(uStijl<2.5) {
    // Strip: drie vlakke tinten met harde randen, arceringen in de schaduw en een dikke inktlijn. De mouw hoort bij haar shirt.
    float l=dif*mix(.35,1.,s)+.05*(k-.5), h=smoothstep(.3,.7,ao); if(uMouw>0.&&bu<bo&&distance(p,uBol.xyz)>uBol.w) stof=smoothstep(uMouw+1.,uMouw-1.,langs);
    vec3 a1=mix(vec3(.93,.72,.50),vec3(.56,.74,.65),stof), a2=mix(vec3(.83,.55,.39),vec3(.31,.52,.52),stof), a3=mix(vec3(.60,.35,.29),vec3(.23,.38,.41),stof);
    kl=mix(a3,a2,smoothstep(.40,.43,l*mix(.75,1.,h))); kl=mix(kl,a1,smoothstep(.84,.87,l*mix(.8,1.,h)));
    kl=mix(kl,mix(vec3(.90,.66,.52),vec3(.98,.84,.70),step(.7,dif)),nagel*.7*(1.-stof));
    float arc=smoothstep(.72,.95,abs(sin((v.x+v.y*.8)*.33)))*smoothstep(.40,.30,l)*smoothstep(.12,.2,l)*.75, inkt=max(buiten,smoothstep(.72,.92,1.-ao)*.85+smoothstep(.90,.97,kant)*.9);
    inkt=max(inkt,max(nrand*.75,plooi*.55*smoothstep(.35,.55,k))); inkt=max(inkt,arc); if(uMouw>0.&&bu<bo) inkt=max(inkt,1.-smoothstep(2.2,3.6,abs(langs-uMouw)));
    kl=mix(kl,vec3(.035,.03,.03),clamp(inkt,0.,1.)*(1.-buiten*.0));
  } else if(uStijl<3.5) {
    // Kat: zachte vacht met strepen, lichte tenen en een gloed langs de rand.
    float vezel=wolk(vec2(hq.x*.035+wolk(hq*.05)*1.5,hq.y*.42))*.6+wolk(vec2(hq.x*.08,hq.y*.95+9.))*.4, teen=1.-smoothstep(0.,1.,clamp((distance(p,uBol.xyz)-uBol.w*.55)/(uBol.w*.55),0.,1.));
    float l=clamp(.30+.62*dif*mix(.6,1.,s)+(vezel-.5)*.34,0.,1.); kl=mix(vec3(.62,.27,.10),vec3(.93,.57,.29),smoothstep(.15,.6,l)); kl=mix(kl,vec3(.98,.74,.46),smoothstep(.65,1.,l)); kl*=mix(vec3(.80,.72,.66),vec3(1.),teen);
    float baan=smoothstep(.25,.85,sin(hq.x*.062+wolk(hq*.03)*2.4))*(1.-teen); kl=mix(kl,kl*vec3(.93,.66,.42),baan*.75); kl=mix(kl,mix(vec3(.80,.55,.38),vec3(1.,.90,.76),l),teen*.72);
    kl*=mix(vec3(.55,.40,.34),vec3(1.),smoothstep(.05,.85,ao)); kl=mix(kl,vec3(1.,.80,.53),max(buiten*.75,smoothstep(.55,1.,kant)*.55)*(.55+.45*vezel));
  } else {
    // Aquarel: papier als huid, een warme wassing in de schaduw en een inktlijn van wisselende dikte.
    vec3 papier=vec3(.996,.985,.955); float sch=1.-dif*mix(.62,1.,s); sch=smoothstep(.50,.78,sch*.85+(1.-ao)*.5+(k-.5)*.13); kl=mix(papier,vec3(.955,.73,.585),sch*.8); kl=mix(kl,vec3(.86,.52,.38),smoothstep(.5,1.,1.-ao)*.55+sch*smoothstep(.6,.9,k)*.22);
    kl=mix(kl,vec3(.90,.56,.44),nagel*.42); float inkt=max(buiten,smoothstep(.70,.92,1.-ao)*.6+smoothstep(.86,.97,kant)*.55); inkt=max(inkt,max(nrand*.42,plooi*.26*smoothstep(.3,.6,k))); 
    kl=mix(kl,vec3(.075,.06,.055),clamp(inkt,0.,1.)); kl+=(k-.5)*.02;
  }
  float a=rand+sch0*(1.-rand); gl_FragColor=vec4(kl*rand+schk*sch0*(1.-rand),a);
}`;
const ruis = (t, s) => (Math.sin(t * 1.1 + s * 7.3) + Math.sin(t * 1.73 + s * 3.1) * .7 + Math.sin(t * .61 + s * 5.7) * .9) / 2.6;
const min = (a, b) => a.map((q, i) => q - b[i]), plus = (a, b, k = 1) => a.map((q, i) => q + b[i] * k), maal = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2], kruis = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]], een = a => { const l = Math.hypot(...a) || 1; return a.map(q => q / l); };
class Arm {
  constructor(kant, stijl) { this.kant = kant; this.s = stijl; this.p = this.houding("weg"); this.v = this.p.map(() => 0); this.doel = "weg"; }
  houding(n) { return this.s.plek[n] ? [...this.s.plek[n]] : V[n].map((q, i) => i < 3 ? q * (this.s.schaal || 1) : q); }
  stap(dt, t, druk, nadruk) {
    const d = this.houding(this.doel), s = this.kant > 0 ? 3 : 8, g = this.s.schaal || 1;
    if (this.doel !== "weg") {
      d[0] += 7 * g * ruis(t * .8, s); d[1] += 7 * g * ruis(t * .7, s + 1); d[3] += .06 * ruis(t * .9, s + 2);
      d[0] += druk * 30 * g * ruis(t * 1.9, s + 3); d[1] += (druk * 32 * ruis(t * 2.1, s + 4) - nadruk * druk * 36) * g; d[2] += druk * 34 * ruis(t * 1.7, s + 7);
      d[3] += druk * .3 * ruis(t * 1.7, s + 5); d[4] += druk * .24 * ruis(t * 1.5, s + 8); d[6] += druk * .4 * ruis(t * 1.2, s + 6);
      if (!this.s.poot) for (let i = 9; i < 13; i++) if (d[i] < .5) d[i] = Math.max(0, d[i] + .08 * (1 + ruis(t * 1.3, s + i)) * (.4 + druk));
      if (this.doel === "zwaai") { d[3] += .36 * Math.sin(t * 9); d[0] += 16 * g * Math.sin(t * 9 - .5); }
      if (this.doel === "tel") d[1] -= 16 * Math.max(0, Math.sin(t * 5));
    }
    for (let q = 0; q < 2; q++) for (let i = 0; i < d.length; i++) { const h = dt / 2; this.v[i] += ((d[i] - this.p[i]) * 80 - this.v[i] * 15) * h; this.p[i] += this.v[i] * h; }
  }
  // Zet de houding om naar botjes in de ruimte: x, y en z met een straal.
  botten(adem = 0) {
    const h = this.p, {maat: M, as, dik, schouder, lengte: [A, B]} = this.s, k = this.kant, S = [schouder[0], schouder[1] - adem, -12];
    // Elleboog: boven- en onderarm houden hun lengte, de elleboog wijst naar beneden en naar buiten.
    let r = h.slice(0, 3), l = Math.hypot(...r); const L = Math.min(Math.max(l, 60), A + B - 4); r = een(r); const W = plus(S, r, L), x = (A * A - B * B + L * L) / (2 * L), hoog = Math.sqrt(Math.max(0, A * A - x * x)); const op = Math.min(1, Math.max(0, .7 - r[1])); let pool = [.34 + .16 * op, .9, -.25 + .72 * op]; pool = een(plus(pool, r, -maal(pool, r))); const E = plus(plus(S, r, x), pool, hoog), arm = een(min(W, E)), dikE = dik[2] - 4 * (1 - Math.min(1, Math.max(0, (L - 120) / (A + B - 160))));
    // De pols knikt nooit verder dan een echte pols: wijst de hand te ver weg, dan draait ze bij naar de onderarm.
    let F = een(h.slice(3, 6)); const recht = maal(F, arm), grens = .86; if (recht < grens) { const opzij = een(plus(F, arm, -recht)); F = een(plus(arm.map(q => q * grens), opzij, Math.sqrt(1 - grens * grens))); }
    const T0 = h.slice(6, 9), T = een(plus(T0, F, -maal(T0, F))), N = kruis(T, F), schar = een(kruis(min(E, S), arm));
    const breed = een(plus(T, arm, -maal(T, arm))), kruisend = maal(schar, breed) < 0 ? -1 : 1, bot2 = k2 => [m0(plus(E, schar, 3 * k2 * kruisend), dikE - 2), m0(plus(plus(W, breed, 10.5 * k2 * M), arm, 2), (this.s.pols || 14.2) * M)];
    function m0(p, r) { return [k > 0 ? p[0] : 2 * as - p[0], p[1], p[2], r]; }
    const m = (p, r) => [k > 0 ? p[0] : 2 * as - p[0], p[1], p[2], r], richt = ([x, y, z]) => { const q = [0, 1, 2].map(i => -T[i] * x - F[i] * y + N[i] * z); return [k * q[0], q[1], q[2]]; };
    const punt = ([x, y, z], r) => m([0, 1, 2].map(i => W[i] + (-T[i] * x - F[i] * y + N[i] * z) * M), r * M);
    const V = [], NN = [], Top = [], R = [], nagel = (tip, r, dir, rug) => { const u = richt(rug), w = richt(dir); Top.push(tip[0] + (u[0] * r * .8 - w[0] * 1.5) * M, tip[1] + (u[1] * r * .8 - w[1] * 1.5) * M, tip[2] + (u[2] * r * .8 - w[2] * 1.5) * M); NN.push(...u); R.push(...w); };
    const poot = this.s.poot; (poot ? poot.map(q => [0, ...q]) : [[h[9], -25, -82, 74, 9.6, 6.6], [h[10], -8, -88, 84, 9.8, 6.8], [h[11], 9, -84, 77, 9.4, 6.5], [h[12], 24, -73, 59, 8.2, 5.6]]).forEach(([b, x, y, l, ra, rb]) => {
      const r = x / 27 * (.02 + .2 * h[14]) * (1 - Math.min(1, b) * .8); let p = [x, y, -2], g = 0, dir, rug; V.push(...punt(p, ra + 1));
      [[.45, 1], [.30, 1.25], [.25, .8]].forEach(([deel, q], i) => { g += b * q * (b > .9 ? 1 : 1.3); const c = Math.cos(g), s = Math.sin(g); dir = [Math.sin(r) * c, -Math.cos(r) * c, s]; rug = [Math.sin(r) * s, -Math.cos(r) * s, -c]; p = p.map((q, j) => q + dir[j] * l * deel); V.push(...punt(p, ra + (rb - ra) * (i + 1) / 3)); });
      nagel(V.slice(-4), rb, dir, rug);
    });
    const D = .18 + .72 * h[13], t = een([Math.sin(D) * -.95, -Math.cos(D), .34]), a = [-31, -40, 11], b = plus(a, t, 32), c = plus(b, plus(t, [-.02, -.12, .02]), 25), Q = [-.78, .1, -.6];
    const duimen = [...punt([-13, -11, 6], 14), ...punt(a, 11), ...punt(b, 9.2), ...punt(c, 7.1)]; nagel(duimen.slice(-4), 7.1, t, een(plus(Q, t, -maal(Q, t))));
    if (poot) { const a = punt([0, -6, 2], 20), b = punt([0, -16, 3], 20); duimen.splice(0, 16, ...a, ...b, ...a, ...b); }  // een poot heeft geen duim
    const mid = poot ? [...[-15, -5, 5, 15].flatMap(x => punt([x, -14, 0], 23)), ...punt([0, -24, 8], 22)] : [...[[-9, 12.5], [-3, 13], [4, 13], [10, 12.5]].flatMap(([x, r]) => punt([x, -4, 0], r)), ...punt([16, -30, 4], 12.5)];
    const bol = m(plus(W, F, 78 * M), 0), pt = [V, duimen, mid]; for (const l of pt) for (let i = 0; i < l.length; i += 4) bol[3] = Math.max(bol[3], Math.hypot(l[i] - bol[0], l[i + 1] - bol[1], l[i + 2] - bol[2]) + l[i + 3]);
    return {V, duimen, mid, N: NN, Top, R, S: m(S, dik[0]), E: m(E, dikE), A: [...bot2(1), ...bot2(-1)].flat(), bol};
  }
}
export class Armen {
  constructor(doek, naam, beeld) {
    this.doek = doek; const s = STIJL[naam]; this.s = s; this.r = new Arm(1, s); this.l = new Arm(-1, s); this.t = 0; this.fijn = (globalThis.devicePixelRatio || 1) < 1.5 ? 1.5 : 1; this.wissel = 0; this.sinds = 0; this.aan = true;
    const gl = this.gl = doek.getContext("webgl", {alpha: true, antialias: false, powerPreference: "low-power"}); if (!gl) throw new Error("dit toestel heeft geen WebGL");
    const P = gl.createProgram(); for (const [soort, b] of [[gl.VERTEX_SHADER, HOEK], [gl.FRAGMENT_SHADER, HUID]]) { const x = gl.createShader(soort); gl.shaderSource(x, b); gl.compileShader(x); if (!gl.getShaderParameter(x, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(x)); gl.attachShader(P, x); }
    gl.linkProgram(P); gl.useProgram(P); this.u = new Proxy({}, {get: (o, k) => k in o ? o[k] : o[k] = gl.getUniformLocation(P, k)});
    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer()); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([0, 0, 1, 0, 0, 1, 1, 1]), gl.STATIC_DRAW); const a = gl.getAttribLocation(P, "p"); gl.enableVertexAttribArray(a); gl.vertexAttribPointer(a, 2, gl.FLOAT, false, 0, 0);
    gl.bindTexture(gl.TEXTURE_2D, gl.createTexture()); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, 1, 1, 0, gl.RGBA, gl.UNSIGNED_BYTE, new Uint8Array(4)); for (const [k, w] of [[gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE], [gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR]]) gl.texParameteri(gl.TEXTURE_2D, k, w);
    // Haar tekening is nodig om te weten waar de schaduw van de armen valt.
    const im = new Image(); this.laden = new Promise((k, f) => { im.onload = () => { gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, true); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, im); k(); }; im.onerror = f; im.src = beeld; });
    gl.enable(gl.BLEND); gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA);
  }
  // fase: rust, luister, denk, spreek of groet
  stap(dt, fase, {praat = 0, nadruk = 0} = {}) {
    const t = this.t += dt; let r = "weg", l = "weg";
    if (this.aan) {
      if (fase !== this.vorig) this.sinds = t;
      // Hand aan het oor als ze begint te luisteren, en daarna af en toe opnieuw.
      if (fase === "luister") r = (t - this.sinds) % 9 < 4.5 ? "oor" : "weg"; else if (fase === "denk") r = "kin"; else if (fase === "groet") r = "zwaai";
      else if (fase === "spreek") { if (this.vorig !== "spreek" || t > this.wissel) { const K = [["open", "open"], ["hoog", "weg"], ["samen", "samen"], ["tel", "weg"], ["open", "hoog"], ["weg", "open"]].filter(k => k !== this.nu); this.nu = K[Math.random() * K.length | 0]; this.wissel = t + 1.5 + Math.random() * 1.3; } [r, l] = this.nu; }
    }
    this.vorig = fase; this.r.doel = r; this.l.doel = l; this.r.stap(dt, t, praat, nadruk); this.l.stap(dt, t, praat, nadruk);
  }
  // `fijn` onder 1 tekent de armen met minder beeldpunten, voor een trager toestel.
  teken(schaal, adem = 0) {
    let [s, px, py, w, h] = schaal; const q = this.fijn; w = Math.round(w * q); h = Math.round(h * q); s *= q; px *= q; py *= q;
    const d = this.doek, gl = this.gl, U = this.u; if (d.width !== w || d.height !== h) { d.width = w; d.height = h; } gl.viewport(0, 0, w, h); gl.clearColor(0, 0, 0, 0); gl.clear(gl.COLOR_BUFFER_BIT);
    const onder = (h - py) / s; gl.uniform2f(U.uPlek, px / w, py / h); gl.uniform2f(U.uSchaal, s / w, s / h);
    for (const arm of [this.l, this.r]) {
      const B = arm.botten(adem); let x0 = 1e9, x1 = -1e9, y0 = 1e9, y1 = -1e9, z1 = -1e9; for (const r of [B.V, B.duimen, B.mid, B.S, B.E, B.A]) for (let i = 0; i < r.length; i += 4) { const q = r[i + 3]; x0 = Math.min(x0, r[i] - q); x1 = Math.max(x1, r[i] + q); y0 = Math.min(y0, r[i + 1] - q); y1 = Math.max(y1, r[i + 1] + q); z1 = Math.max(z1, r[i + 2] + q); }
      gl.uniform4f(U.uVak, x0 - 60, y0 - 6, x1 + 60, Math.min(onder, y1 + 120)); gl.uniform1f(U.uZ, z1 + 4); gl.uniform1f(U.uK, arm.kant); const vl = arm.s.vlak || [0, 0, 768, arm.s.hoogte]; gl.uniform2f(U.uLijfMaat, vl[2], vl[3]); gl.uniform2f(U.uLijfPlek, vl[0], vl[1]); gl.uniform1f(U.uMouw, arm.s.mouw || 0); const op = Math.min(1, Math.max(0, (270 - arm.p[1]) / 150)); gl.uniform1f(U.uZicht, arm.s.poot ? op * op * (3 - 2 * op) : 1);
      gl.uniform4fv(U.uV, B.V); gl.uniform4fv(U.uD, B.duimen); gl.uniform4fv(U.uM, B.mid); gl.uniform4fv(U.uS, B.S); gl.uniform4fv(U.uE, B.E); gl.uniform2f(U.uSpier, arm.s.dik[1], arm.s.dik[3]); gl.uniform4fv(U.uA, B.A); gl.uniform4fv(U.uBol, B.bol); gl.uniform3fv(U.uN, B.N); gl.uniform3fv(U.uTop, B.Top); gl.uniform3fv(U.uRicht, B.R); gl.uniform1f(U.uMaat, arm.s.maat); gl.uniform1f(U.uPunt, 1.1 / s); gl.uniform1f(U.uLijn, arm.s.lijn ?? (arm.s.nr ? 2.6 : 0)); gl.uniform1f(U.uStijl, arm.s.nr); gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4);
    }
  }
  weg() { this.gl.getExtension("WEBGL_lose_context")?.loseContext(); }
}
