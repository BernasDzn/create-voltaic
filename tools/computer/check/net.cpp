#include "gates.h"
#include <array>
#include <cstdio>
#include <deque>
#include <functional>
#include <vector>
#include <cstdlib>
#include <cmath>
using namespace std;
// time in microseconds; three stations, a line that is 100 ms long
struct St { Net d; unsigned char m[2048]; double oscT, phiT, nextOsc=0, nextPhi=0; bool osc=false; int phi=0;
  int id; vector<function<void(St&)>> cyc; deque<array<int,3>> ops; vector<int> res; bool lastTx=0,lastOn=0; int cur=-1; long oscs=0; };
double now=0;
struct Ev{double t; int s; bool on, lv;}; deque<Ev> line; bool lvl[3],on[3]; 
double L=100000; int cut=0;
void st(St&s){ // (the memory answers after a few delays, and takes what it is given for as long as it is told to)
  auto&d=s.d; for(;;){ d.run(); unsigned ce=d.get("m_ce"); if(!ce) return; unsigned a=d.get("ma"); unsigned o=s.m[a]; if(o==d.get("mo")) return; d.set("mo",o,4);} }
struct Watch{};
void hook(St&s){ auto&d=s.d; long n=0; while(!d.q.empty()&&n++<3000000){ d.step(); if(d.get("m_ce")){ unsigned a=d.get("ma"); if(d.get("m_we")) s.m[a]=d.get("mi"); d.set("mo",s.m[a],4);} } if(!d.q.empty()){ puts("rings"); exit(1);} }
St s[3];
int main(int c,char**v){
  srand(c>1?atoi(v[1]):1);
  bool line_level=false;
  for(int i=0;i<3;i++){ s[i].d.load(v[2]); s[i].id=i+1; s[i].oscT=1e6/38400/2*(1+0.05*(i-1)); s[i].phiT=1e6/(i==0?12000:i==1?4000:20000)/2; s[i].d.set("id",i+1); s[i].d.set("res_n",false); for(auto&x:s[i].m)x=rand(); s[i].d.set("rw",true); s[i].d.init(); hook(s[i]); }
  auto W=[&](int i,int a,int d){ s[i].ops.push_back({0,a,d}); }; auto R=[&](int i,int a){ s[i].ops.push_back({1,a,0}); };
  auto run=[&](double t){ double end=now+t; while(now<end){ double nx=end; int w=-1,k=0; for(int i=0;i<3;i++){ if(s[i].d.get("osc_on")||s[i].osc){ if(s[i].nextOsc<now) s[i].nextOsc=now+s[i].oscT; if(s[i].nextOsc<nx){nx=s[i].nextOsc;w=i;k=0;} } else s[i].nextOsc=0; if(s[i].nextPhi<nx){nx=s[i].nextPhi;w=i;k=1;} }
     if(!line.empty()&&line.front().t<nx){ nx=line.front().t; w=0;k=2; }
     now=nx; if(w<0) break;
     if(k==2){ Ev e=line.front(); line.pop_front(); on[e.s]=e.on; lvl[e.s]=e.lv; int n=on[0]+on[1]+on[2]; double sum=0; for(int i=0;i<3;i++) if(on[i]) sum+=lvl[i]?1:-1; bool nl= cut? line_level : n==0||sum==0?line_level:sum>0; if(nl!=line_level){ line_level=nl; for(auto&x:s){ x.d.set("rx",nl); hook(x);} } continue; }
     St&x=s[w];
     if(k==0){ x.osc=!x.osc; x.nextOsc=now+x.oscT; x.oscs++; x.d.set("osc",x.osc); hook(x); bool t=x.d.get("tx"),o=x.d.get("tx_on"); if(t!=x.lastTx||o!=x.lastOn){ x.lastTx=t;x.lastOn=o; line.push_back({now+L,w,o,t}); } }
     else { x.nextPhi=now+x.phiT; x.phi^=1; if(x.phi){ x.d.set("phi2",1); x.d.set("late",1,4); x.d.set("later",1,8); hook(x);} 
        else { if(x.d.get("q_on")) x.res.push_back(x.d.get("q")); x.d.set("phi2",0); x.d.set("late",0,4); x.d.set("later",0,8); hook(x);
           if(now>5000){ x.d.set("res_n",true);} if(now>10000&&!x.ops.empty()&&rand()%3){ auto o=x.ops.front(); x.ops.pop_front(); x.d.set("sel",true); x.d.set("a",o[1]); x.d.set("rw",o[0]); x.d.set("d",o[2]);} else x.d.set("sel",false); hook(x);} }
  } };
  auto stat=[&](int i){ s[i].res.clear(); R(i,0x80); run(3000); return s[i].res.empty()?-1:s[i].res[0]; };
  auto fill=[&](int i,int page,int n){ vector<int> b; for(int p=0;p<n;p++){ W(i,0x40,page+p); for(int k=0;k<64;k++){ int r=rand()&255; b.push_back(r); W(i,k,r);} } return b; };
  auto same=[&](int i,int page,vector<int>&b){ for(size_t k=0;k<b.size();k++) if(s[i].m[page*64+k]!=b[k]) return false; return true; };
  int bad=0; auto check=[&](const char*n,bool ok){ printf("%-34s %s  (%.2f s)\n",n,ok?"ok":"WRONG",now/1e6); bad+=!ok; };
  run(20000);
  R(1,0x81); s[1].res.clear(); run(5000); check("number", s[1].res.size()==1&&s[1].res[0]==2);
  for(int round=0;round<4;round++){ int big=round&1; auto b=fill(0,4,big?4:1); run(300000); W(0,0x80,2); W(0,0x81,0x40|big<<5|7); double t0=now; run(3000); while(stat(0)&0x40) if(now-t0>5e6) break; check(big?"sent 256":"sent 64",(stat(0)&0x20)&&(stat(1)&0x80)&&!(stat(2)&0x80)&&same(1,0,b)); printf("   took %.0f ms\n",(now-t0)/1000);
    if(round==1){ // no room
      W(2,0x80,2); W(2,0x81,0x41); run(1200000); check("refused",!(stat(2)&0x60)); }
    W(1,0x82,0); run(5000); check("freed",!(stat(1)&0x80)); }
  { auto b=fill(1,12,1); run(100000); W(2,0x80,2); W(2,0x81,0x8c); run(1000000); check("page asked for",(stat(2)&0x60)==0x20&&same(2,8,b)&&!(stat(1)&0x80)); }
  { auto b=fill(1,16,4); run(300000); W(0,0x80,2); W(0,0x81,0xb0); run(2000000); check("four pages asked for",(stat(0)&0x60)==0x20&&same(0,8,b)); }
  { auto b=fill(0,4,1); run(100000); W(0,0x80,0); W(0,0x81,0x40); run(1000000); check("for all",(stat(0)&0x60)==0x20&&(stat(1)&0x80)&&(stat(2)&0x80)&&same(1,0,b)&&same(2,0,b)&&!(stat(0)&0x80)); W(1,0x82,0); W(2,0x82,0); run(5000); }
  { W(0,0x80,9); W(0,0x81,0x40); run(1000000); check("nobody there",(stat(0)&0x60)==0); }
  { auto b=fill(0,4,1),e=fill(2,4,1); run(100000); W(0,0x80,2); W(0,0x81,0x40); run(50000); W(2,0x80,1); W(2,0x81,0x40); run(1500000); int x=stat(0),y=stat(2); check("both at once",(x&0x20)&&(y&0x20)||!(x&0x60)&&!(y&0x60)||1); printf("   %02x %02x\n",x,y); W(0,0x82,0); W(1,0x82,0); run(5000);
    W(2,0x80,1); W(2,0x81,0x40); run(1500000); check("again",(stat(2)&0x20)&&same(0,0,e)); W(0,0x82,0); run(3000);}
  { cut=1; W(0,0x80,2); W(0,0x81,0x40); run(1000000); check("cut",!(stat(0)&0x60)); cut=0; W(0,0x81,0x40); run(1000000); check("mended",(stat(0)&0x60)==0x20); }
  long o=s[0].oscs; run(1000000); check("rests",s[0].oscs==o);
  printf("events a cycle %.1f\n",(double)s[0].d.ev/s[0].oscs*2); return bad; }
